package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppConfig
import com.example.data.AppRoute
import com.example.data.CartItem
import com.example.data.ChatMessage
import com.example.data.CheckoutStep
import com.example.data.CouponResult
import com.example.data.FilterState
import com.example.data.LocalStore
import com.example.data.OrderRecord
import com.example.data.PincodeLocation
import com.example.data.Product
import com.example.data.ProfileSection
import com.example.data.ReviewItem
import com.example.data.SavedAddress
import com.example.data.SelaiBazarRepository
import com.example.data.ServiceabilityResult
import com.example.data.SortOption
import com.example.data.StoreNotification
import com.example.data.UiNotice
import com.example.data.UserProfile
import com.example.data.VideoStat
import com.example.firebase.SelaiBazarFirestoreRepository
import com.example.notifications.StoreNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs

data class StoreUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val darkMode: Boolean = false,
    val autoNotificationsEnabled: Boolean = true,
    val notificationPermissionGranted: Boolean = false,
    val products: List<Product> = emptyList(),
    val reviews: List<ReviewItem> = emptyList(),
    val videoStats: Map<String, VideoStat> = emptyMap(),
    val likedVideos: Set<String> = emptySet(),
    val notifications: List<StoreNotification> = emptyList(),
    val unreadNotifCount: Int = 0,
    val seenNotifTags: Set<String> = emptySet(),
    val promoBannerNote: String = "",
    val globalPromoEnabled: Boolean = true,
    val cart: List<CartItem> = emptyList(),
    val wishlist: Set<String> = emptySet(),
    val recentViewedIds: List<String> = emptyList(),
    val searchHistory: List<String> = emptyList(),
    val categoryCounts: Map<String, Int> = emptyMap(),
    val user: UserProfile = UserProfile(),
    val savedAddress: SavedAddress = SavedAddress(),
    val deliveryPincode: String = "",
    val serviceability: ServiceabilityResult? = null,
    val checkingServiceability: Boolean = false,
    val orders: List<OrderRecord> = emptyList(),
    val isOrdersLoading: Boolean = false,
    val filterState: FilterState = FilterState(),
    val searchQuery: String = "",
    val routeStack: List<AppRoute> = listOf(AppRoute.Home),
    val profileSection: ProfileSection = ProfileSection.MENU,
    val checkoutStep: CheckoutStep = CheckoutStep.ADDRESS,
    val appliedCoupon: CouponResult? = null,
    val useCoinsAtCheckout: Boolean = false,
    val isPlacingOrder: Boolean = false,
    val lastPlacedOrder: OrderRecord? = null,
    val pendingOnlineOrderId: String? = null,
    val pendingPaymentRedirectUrl: String? = null,
    val authBusy: Boolean = false,
    val otpSentMessage: String? = null,
    val chatSessionId: String = "CHAT_NEW",
    val chatMessages: List<ChatMessage> = emptyList(),
    val orderChatMessages: Map<String, List<ChatMessage>> = emptyMap(),
    val deviceId: String = ""
) {
    val currentRoute: AppRoute get() = routeStack.lastOrNull() ?: AppRoute.Home
    val cartCount: Int get() = cart.sumOf { it.quantity }
    val cartSubtotal: Int get() = cart.sumOf { it.lineTotal }
    val cartMrpTotal: Int get() = cart.sumOf { it.lineOldTotal }
    val cartSavings: Int get() = (cartMrpTotal - cartSubtotal).coerceAtLeast(0)
    val categories: List<String> get() = products.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    val brands: List<String> get() = products.map { it.brand }.filter { it.isNotBlank() }.distinct().sorted()
    val reelProducts: List<Product> get() = products.filter { it.video.isNotBlank() }
    val maxRedeemableCoins: Int
        get() = if (user.isLoggedIn) AppConfig.maxRedeemableCoins(cartSubtotal, user.coins, user.spend60d) else 0
    val appliedCoinsDiscount: Int
        get() = if (useCoinsAtCheckout) maxRedeemableCoins else 0
    val couponDiscount: Int
        get() = if (appliedCoupon?.valid == true) appliedCoupon.discountAmount.coerceAtMost(cartSubtotal) else 0
    val shippingFee: Int
        get() = AppConfig.calculateShippingFee(cart, deliveryPincode.ifBlank { savedAddress.pincode }, cartSubtotal)
    val includedGst: Double
        get() = AppConfig.calculateIncludedGst(cart)
    val payableTotal: Int
        get() = (cartSubtotal + shippingFee - couponDiscount - appliedCoinsDiscount).coerceAtLeast(0)
}

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = SelaiBazarRepository()
    private val firestoreRepo = SelaiBazarFirestoreRepository(application.applicationContext)
    private val localStore = LocalStore(application.applicationContext)

    private val _uiState = MutableStateFlow(StoreUiState())
    val uiState: StateFlow<StoreUiState> = _uiState.asStateFlow()

    private val _notices = MutableSharedFlow<UiNotice>(extraBufferCapacity = 8)
    val notices: SharedFlow<UiNotice> = _notices.asSharedFlow()

    private var pollingJob: Job? = null
    private var firestoreWishlistJob: Job? = null
    private var orderStatusSnapshot: Map<String, String> = emptyMap()

    init {
        StoreNotificationHelper.createChannels(application)
        viewModelScope.launch {
            hydrateLocalState()
            refreshCatalogAndMeta(showSpinner = true)
            startAutoNotificationSyncLoop()
            if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                startFirestoreWishlistSync()
            }
        }
    }

    private suspend fun hydrateLocalState() {
        val deviceId = localStore.getOrCreateDeviceId()
        val darkMode = localStore.getDarkMode()
        val autoNotif = localStore.getAutoNotifEnabled()
        val permGranted = StoreNotificationHelper.hasNotificationPermission(getApplication())
        val user = localStore.loadUser() ?: UserProfile()
        val addr = localStore.loadAddress().let {
            if (it.fullName.isNotBlank() || it.houseStreet.isNotBlank()) it else user.savedAddress
        }
        val pin = localStore.getPincode().ifBlank { addr.pincode }
        val wishlist = localStore.loadWishlist()
        val recent = localStore.loadRecentViewed().map { it.first }
        val searches = localStore.loadSearchHistory()
        val catCounts = localStore.loadCategoryCounts()
        val seenTags = localStore.loadSeenNotificationTags()
        val chatId = localStore.getOrCreateChatSessionId()
        val chatHistory = localStore.loadChatHistory()
        orderStatusSnapshot = localStore.loadOrderStatusSnapshot()

        val initialChat = if (chatHistory.isEmpty()) {
            listOf(
                ChatMessage(
                    id = "welcome",
                    sender = "support",
                    text = "Namaste! Welcome to SelaiBazar Support. Ask about orders, delivery PIN, returns, Coins, or tailoring supplies."
                )
            )
        } else chatHistory

        _uiState.update {
            it.copy(
                deviceId = deviceId,
                darkMode = darkMode,
                autoNotificationsEnabled = autoNotif,
                notificationPermissionGranted = permGranted,
                user = user,
                savedAddress = addr,
                deliveryPincode = pin,
                wishlist = wishlist,
                recentViewedIds = recent,
                searchHistory = searches,
                categoryCounts = catCounts,
                seenNotifTags = seenTags,
                chatSessionId = chatId,
                chatMessages = initialChat
            )
        }

        if (user.isLoggedIn) {
            refreshOrders(silent = true)
        }
    }

    private fun startAutoNotificationSyncLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                delay(45_000L)
                if (_uiState.value.autoNotificationsEnabled) {
                    syncNotificationsAndOrdersQuietly()
                }
            }
        }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        viewModelScope.launch {
            localStore.setNotifPrompted(true)
            _uiState.update { it.copy(notificationPermissionGranted = granted) }
            registerPushSubscriber(if (granted) "granted" else "denied")
            if (granted) {
                _notices.tryEmit(UiNotice.Success("Auto notifications enabled for orders & offers."))
            }
        }
    }

    fun setAutoNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            localStore.setAutoNotifEnabled(enabled)
            _uiState.update { it.copy(autoNotificationsEnabled = enabled) }
            registerPushSubscriber(
                if (enabled && _uiState.value.notificationPermissionGranted) "granted" else "disabled"
            )
        }
    }

    fun refreshPermissionStatus() {
        val granted = StoreNotificationHelper.hasNotificationPermission(getApplication())
        _uiState.update { it.copy(notificationPermissionGranted = granted) }
    }

    private fun registerPushSubscriber(status: String) {
        viewModelScope.launch {
            val s = _uiState.value
            val topCat = s.categoryCounts.maxByOrNull { it.value }?.key.orEmpty()
            val keywords = s.searchHistory.take(5).joinToString(",")
            runCatching {
                repo.registerPushSubscriber(
                    name = s.user.displayName.ifBlank { "App Guest" },
                    email = s.user.email,
                    phone = s.user.phone,
                    deviceId = s.deviceId,
                    permissionStatus = status,
                    topCategory = topCat,
                    recentKeywords = keywords,
                    wishlistIds = s.wishlist
                )
            }
        }
    }

    fun refreshCatalogAndMeta(showSpinner: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = showSpinner && it.products.isEmpty(),
                    isRefreshing = !showSpinner,
                    errorMessage = null
                )
            }
            val productsResult = repo.fetchProducts()
            val meta = repo.fetchMetaSync()

            productsResult.onSuccess { rawProducts ->
                val reviewsByProduct = meta.reviews.groupBy { it.productId }
                val enriched = rawProducts.map { p ->
                    val pReviews = reviewsByProduct[p.id].orEmpty()
                    val avg = if (pReviews.isNotEmpty()) pReviews.map { it.rating }.average() else 0.0
                    p.copy(
                        soldCount = meta.soldStock[p.id] ?: p.soldCount,
                        avgRating = avg,
                        reviewCount = pReviews.size
                    )
                }

                // Restore persisted cart items against live catalog
                val cartRefs = localStore.loadCartRefs()
                val currentCart = if (_uiState.value.cart.isEmpty() && cartRefs.isNotEmpty()) {
                    cartRefs.mapNotNull { ref ->
                        val p = enriched.firstOrNull { it.id == ref.productId } ?: return@mapNotNull null
                        val price = p.unitPriceFor(ref.size)
                        CartItem(
                            key = ref.key.ifBlank { "${p.id}_${ref.color}_${ref.size}" },
                            product = p,
                            color = ref.color,
                            size = ref.size,
                            quantity = ref.quantity.coerceAtLeast(p.minQty),
                            unitPrice = if (price > 0) price else ref.unitPrice
                        )
                    }
                } else {
                    _uiState.value.cart.mapNotNull { item ->
                        val updated = enriched.firstOrNull { it.id == item.product.id } ?: return@mapNotNull null
                        item.copy(product = updated, unitPrice = updated.unitPriceFor(item.size))
                    }
                }

                handleIncomingNotifications(meta.notifications)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        products = enriched,
                        reviews = meta.reviews,
                        videoStats = meta.videoStats,
                        notifications = meta.notifications,
                        promoBannerNote = meta.promoBannerNote,
                        globalPromoEnabled = meta.globalPromoEnabled,
                        cart = currentCart,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = err.message ?: "Unable to connect to SelaiBazar catalog."
                    )
                }
            }
        }
    }

    private suspend fun syncNotificationsAndOrdersQuietly() {
        val list = repo.fetchNotifications()
        if (list.isNotEmpty()) {
            handleIncomingNotifications(list)
            _uiState.update { it.copy(notifications = list) }
        }
        if (_uiState.value.user.isLoggedIn) {
            refreshOrders(silent = true)
        }
    }

    private suspend fun handleIncomingNotifications(list: List<StoreNotification>) {
        if (list.isEmpty()) return
        val seen = _uiState.value.seenNotifTags.toMutableSet()
        val isFirstSeed = seen.isEmpty()
        var newlyUnread = 0

        list.forEachIndexed { index, notif ->
            val tag = notif.uniqueTag
            if (tag !in seen) {
                newlyUnread++
                if (!isFirstSeed && _uiState.value.autoNotificationsEnabled && index < 2) {
                    StoreNotificationHelper.postOfferNotification(
                        context = getApplication(),
                        notificationId = abs(tag.hashCode()),
                        title = notif.title,
                        body = notif.message,
                        productId = if (notif.type == "RESTOCK" || notif.type == "PRODUCT") notif.targetId else ""
                    )
                    seen.add(tag)
                }
            }
        }

        if (isFirstSeed) {
            // Seed existing notifications so user isn't spammed on first open, while showing unread badge for latest
            _uiState.update {
                it.copy(unreadNotifCount = list.size.coerceAtMost(9))
            }
        } else {
            localStore.saveSeenNotificationTags(seen)
            _uiState.update {
                it.copy(
                    seenNotifTags = seen,
                    unreadNotifCount = list.count { n -> n.uniqueTag !in seen }.coerceAtLeast(0)
                )
            }
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            val allTags = _uiState.value.seenNotifTags + _uiState.value.notifications.map { it.uniqueTag }
            localStore.saveSeenNotificationTags(allTags)
            _uiState.update { it.copy(seenNotifTags = allTags, unreadNotifCount = 0) }
        }
    }

    fun toggleDarkMode() {
        viewModelScope.launch {
            val next = !_uiState.value.darkMode
            localStore.setDarkMode(next)
            _uiState.update { it.copy(darkMode = next) }
        }
    }

    // Navigation helpers
    fun navigate(route: AppRoute, clearToRoot: Boolean = false) {
        _uiState.update { state ->
            val nextStack = if (clearToRoot) {
                listOf(route)
            } else if (state.routeStack.lastOrNull() == route) {
                state.routeStack
            } else {
                state.routeStack + route
            }
            state.copy(routeStack = nextStack)
        }
        if (route == AppRoute.Notifications) {
            markNotificationsRead()
        }
        if (route is AppRoute.ProductDetail) {
            trackProductOpen(route.productId)
        }
    }

    fun popBack(): Boolean {
        val state = _uiState.value
        if (state.currentRoute == AppRoute.Profile && state.profileSection != ProfileSection.MENU) {
            _uiState.update { it.copy(profileSection = ProfileSection.MENU) }
            return true
        }
        if (state.currentRoute == AppRoute.CartCheckout && state.checkoutStep != CheckoutStep.ADDRESS) {
            val prev = if (state.checkoutStep == CheckoutStep.PAYMENT) CheckoutStep.CONFIRM else CheckoutStep.ADDRESS
            _uiState.update { it.copy(checkoutStep = prev) }
            return true
        }
        if (state.routeStack.size > 1) {
            _uiState.update { it.copy(routeStack = it.routeStack.dropLast(1)) }
            return true
        }
        if (state.currentRoute != AppRoute.Home) {
            _uiState.update { it.copy(routeStack = listOf(AppRoute.Home)) }
            return true
        }
        return false
    }

    fun openOrdersSection() {
        _uiState.update {
            it.copy(
                routeStack = listOf(AppRoute.Home, AppRoute.Profile),
                profileSection = ProfileSection.ORDERS
            )
        }
        if (_uiState.value.user.isLoggedIn) {
            refreshOrders(silent = false)
        }
    }

    fun setProfileSection(section: ProfileSection) {
        _uiState.update { it.copy(profileSection = section) }
        if (section == ProfileSection.ORDERS && _uiState.value.user.isLoggedIn) {
            refreshOrders(silent = false)
        }
    }

    fun handleDeepLink(route: String?, targetId: String?) {
        when (route?.lowercase()) {
            "orders" -> openOrdersSection()
            "product" -> if (!targetId.isNullOrBlank()) navigate(AppRoute.ProductDetail(targetId))
            "notifications" -> navigate(AppRoute.Notifications)
        }
    }

    private fun trackProductOpen(productId: String) {
        viewModelScope.launch {
            val product = _uiState.value.products.firstOrNull { it.id == productId } ?: return@launch
            val updatedRecent = (listOf(productId) + _uiState.value.recentViewedIds.filterNot { it == productId }).take(24)
            val now = System.currentTimeMillis()
            localStore.saveRecentViewed(updatedRecent.mapIndexed { idx, id -> id to (now - idx * 1000L) })

            val counts = _uiState.value.categoryCounts.toMutableMap()
            counts[product.category] = (counts[product.category] ?: 0) + 1
            localStore.saveCategoryCounts(counts)

            _uiState.update { it.copy(recentViewedIds = updatedRecent, categoryCounts = counts) }
            runCatching { repo.trackProductView(product) }
        }
    }

    // Search & Filters
    fun updateSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun commitSearch(term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val next = (listOf(clean) + _uiState.value.searchHistory.filterNot { it.equals(clean, true) }).take(10)
            localStore.saveSearchHistory(next)
            _uiState.update { it.copy(searchQuery = clean, searchHistory = next) }
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            localStore.saveSearchHistory(emptyList())
            _uiState.update { it.copy(searchHistory = emptyList()) }
        }
    }

    fun updateFilter(transform: (FilterState) -> FilterState) {
        _uiState.update { it.copy(filterState = transform(it.filterState)) }
    }

    fun resetFilters() {
        _uiState.update { it.copy(filterState = FilterState()) }
    }

    fun filteredProducts(base: List<Product> = _uiState.value.products, query: String = ""): List<Product> {
        val f = _uiState.value.filterState
        val q = query.trim().lowercase()
        var list = base
        if (q.isNotEmpty()) {
            list = list.filter { p ->
                p.title.lowercase().contains(q) ||
                    p.brand.lowercase().contains(q) ||
                    p.category.lowercase().contains(q) ||
                    p.keywords.lowercase().contains(q)
            }
        }
        if (f.category.isNotBlank()) list = list.filter { it.category.equals(f.category, true) }
        if (f.brand.isNotBlank()) list = list.filter { it.brand.equals(f.brand, true) }
        if (f.inStockOnly) list = list.filter { !it.isOutOfStock }

        return when (f.sort) {
            SortOption.RELEVANCE -> list
            SortOption.PRICE_LOW -> list.sortedBy { it.price }
            SortOption.PRICE_HIGH -> list.sortedByDescending { it.price }
            SortOption.DISCOUNT -> list.sortedByDescending { it.discountPct }
            SortOption.TOP_RATED -> list.sortedByDescending { it.avgRating * 10 + it.reviewCount }
        }
    }

    fun recommendedProducts(limit: Int = 10): List<Product> {
        val s = _uiState.value
        val topCats = s.categoryCounts.entries.sortedByDescending { it.value }.map { it.key }.take(3).toSet()
        val recentSet = s.recentViewedIds.toSet()
        val preferred = s.products.filter { it.category in topCats && it.id !in recentSet }
        val others = s.products.filterNot { it in preferred }
        return (preferred + others).take(limit)
    }

    // Wishlist
    fun toggleWishlist(productId: String) {
        viewModelScope.launch {
            val current = _uiState.value.wishlist.toMutableSet()
            val added = if (productId in current) {
                current.remove(productId)
                false
            } else {
                current.add(productId)
                true
            }
            localStore.saveWishlist(current)
            _uiState.update { it.copy(wishlist = current) }
            _notices.tryEmit(
                UiNotice.Info(if (added) "Added to Wishlist" else "Removed from Wishlist")
            )
            if (_uiState.value.user.isLoggedIn) {
                runCatching { repo.syncWishlist(_uiState.value.user, current) }
            }
            if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                val title = _uiState.value.products.firstOrNull { it.id == productId }?.title.orEmpty()
                firestoreRepo.setWishlistItem(productId = productId, title = title, added = added)
            }
        }
    }

    // Cart & Checkout
    fun addToCart(product: Product, color: String, size: String, qty: Int, openCart: Boolean = false) {
        if (product.isOutOfStock) {
            _notices.tryEmit(UiNotice.Error("This product is currently out of stock."))
            return
        }
        val avail = product.availableStockFor(color, size)
        if (avail <= 0) {
            _notices.tryEmit(UiNotice.Error("Selected variant is out of stock."))
            return
        }
        val safeQty = qty.coerceAtLeast(product.minQty).coerceAtMost(avail)
        val unitPrice = product.unitPriceFor(size)
        val key = "${product.id}_${color}_${size}"

        viewModelScope.launch {
            val current = _uiState.value.cart.toMutableList()
            val idx = current.indexOfFirst { it.key == key }
            if (idx >= 0) {
                val updatedQty = (current[idx].quantity + safeQty).coerceAtMost(avail)
                current[idx] = current[idx].copy(quantity = updatedQty, unitPrice = unitPrice)
            } else {
                current.add(
                    CartItem(
                        key = key,
                        product = product,
                        color = color,
                        size = size,
                        quantity = safeQty,
                        unitPrice = unitPrice
                    )
                )
            }
            localStore.saveCartRefs(current)
            _uiState.update {
                it.copy(
                    cart = current,
                    appliedCoupon = null,
                    checkoutStep = if (openCart) CheckoutStep.ADDRESS else it.checkoutStep
                )
            }
            if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                current.firstOrNull { it.key == key }?.let { firestoreRepo.upsertCartItem(it) }
            }
            if (openCart) {
                navigate(AppRoute.CartCheckout)
            } else {
                _notices.tryEmit(UiNotice.Success("Added to Cart"))
            }
        }
    }

    fun updateCartQuantity(key: String, delta: Int) {
        viewModelScope.launch {
            val current = _uiState.value.cart.toMutableList()
            val idx = current.indexOfFirst { it.key == key }
            if (idx < 0) return@launch
            val item = current[idx]
            val avail = item.product.availableStockFor(item.color, item.size)
            val next = item.quantity + delta
            if (next < item.product.minQty) {
                current.removeAt(idx)
            } else {
                current[idx] = item.copy(quantity = next.coerceAtMost(avail.coerceAtLeast(item.product.minQty)))
            }
            localStore.saveCartRefs(current)
            _uiState.update { it.copy(cart = current, appliedCoupon = null) }
            if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                val updatedItem = current.firstOrNull { it.key == key }
                if (updatedItem != null) firestoreRepo.upsertCartItem(updatedItem)
                else firestoreRepo.removeCartItem(key)
            }
        }
    }

    fun removeFromCart(key: String) {
        viewModelScope.launch {
            val current = _uiState.value.cart.filterNot { it.key == key }
            localStore.saveCartRefs(current)
            _uiState.update { it.copy(cart = current, appliedCoupon = null) }
            if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                firestoreRepo.removeCartItem(key)
            }
        }
    }

    fun moveCartItemToWishlist(item: CartItem) {
        removeFromCart(item.key)
        if (item.product.id !in _uiState.value.wishlist) {
            toggleWishlist(item.product.id)
        }
    }

    fun setCheckoutStep(step: CheckoutStep) {
        _uiState.update { it.copy(checkoutStep = step) }
    }

    fun toggleUseCoins(use: Boolean) {
        _uiState.update { it.copy(useCoinsAtCheckout = use) }
    }

    fun applyCoupon(code: String) {
        if (code.isBlank()) return
        viewModelScope.launch {
            val res = repo.validateCoupon(code, _uiState.value.cartSubtotal, _uiState.value.user.email)
            _uiState.update { it.copy(appliedCoupon = res) }
            if (res.valid) _notices.tryEmit(UiNotice.Success(res.message))
            else _notices.tryEmit(UiNotice.Error(res.message))
        }
    }

    fun clearCoupon() {
        _uiState.update { it.copy(appliedCoupon = null) }
    }

    fun checkDeliveryPincode(pin: String, productWeight: Double = 0.35, cod: Boolean = true) {
        val clean = pin.filter { it.isDigit() }.take(6)
        if (clean.length != 6) {
            _notices.tryEmit(UiNotice.Error("Enter a valid 6-digit Indian PIN code."))
            return
        }
        viewModelScope.launch {
            localStore.setPincode(clean)
            _uiState.update { it.copy(deliveryPincode = clean, checkingServiceability = true) }
            val result = repo.checkServiceability(clean, productWeight, cod)
            _uiState.update { it.copy(serviceability = result, checkingServiceability = false) }
        }
    }

    suspend fun lookupPincode(pin: String): PincodeLocation? = repo.lookupPincodeLocation(pin)

    fun saveShippingAddress(address: SavedAddress) {
        viewModelScope.launch {
            localStore.saveAddress(address)
            if (address.pincode.length == 6) {
                localStore.setPincode(address.pincode)
            }
            val updatedUser = _uiState.value.user.copy(savedAddress = address)
            if (updatedUser.isLoggedIn) localStore.saveUser(updatedUser)
            _uiState.update {
                it.copy(
                    savedAddress = address,
                    user = updatedUser,
                    deliveryPincode = address.pincode.ifBlank { it.deliveryPincode }
                )
            }
        }
    }

    fun placeOrder(isOnlinePayment: Boolean, paymentMethodLabel: String, onOnlineRedirect: (String) -> Unit) {
        val s = _uiState.value
        if (s.cart.isEmpty()) {
            _notices.tryEmit(UiNotice.Error("Your cart is empty."))
            return
        }
        if (!s.savedAddress.isComplete) {
            _notices.tryEmit(UiNotice.Error("Please complete your delivery address first."))
            _uiState.update { it.copy(checkoutStep = CheckoutStep.ADDRESS) }
            return
        }
        val zoneBlocked = s.cart.firstOrNull { !AppConfig.checkDeliveryZone(it.product, s.savedAddress.pincode) }
        if (zoneBlocked != null) {
            _notices.tryEmit(
                UiNotice.Error("${zoneBlocked.product.title} is not deliverable to PIN ${s.savedAddress.pincode}.")
            )
            return
        }
        if (!isOnlinePayment && s.cart.any { !it.product.codAllowed }) {
            _notices.tryEmit(UiNotice.Error("One or more items do not allow Cash on Delivery. Choose Online Payment."))
            return
        }

        val orderId = "SB${System.currentTimeMillis().toString().takeLast(8)}"
        val email = s.user.email.ifBlank { "${s.savedAddress.phone.filter { it.isDigit() }.takeLast(10)}@selaibazar.app" }
        val etd = s.serviceability?.etdDate?.ifBlank { s.serviceability.etdRange }.orEmpty()

        viewModelScope.launch {
            _uiState.update { it.copy(isPlacingOrder = true) }
            val result = repo.placeOrder(
                orderId = orderId,
                customerName = s.savedAddress.fullName,
                phone = s.savedAddress.phone,
                email = email,
                shippingAddress = s.savedAddress.toFormattedString(),
                items = s.cart,
                subtotal = s.cartSubtotal,
                shippingFee = s.shippingFee,
                couponCode = s.appliedCoupon?.takeIf { it.valid }?.code.orEmpty(),
                couponDiscount = s.couponDiscount,
                coinsUsed = s.appliedCoinsDiscount,
                gstAmount = s.includedGst,
                totalAmount = s.payableTotal,
                paymentMethod = paymentMethodLabel,
                estimatedDelivery = etd,
                sessionToken = s.user.sessionToken,
                isOnlinePayment = isOnlinePayment
            )
            _uiState.update { it.copy(isPlacingOrder = false) }

            if (!result.success) {
                _notices.tryEmit(UiNotice.Error(result.message))
                return@launch
            }

            if (isOnlinePayment && result.redirectUrl.isNotBlank()) {
                _uiState.update {
                    it.copy(
                        pendingOnlineOrderId = result.orderId,
                        pendingPaymentRedirectUrl = result.redirectUrl
                    )
                }
                onOnlineRedirect(result.redirectUrl)
            } else {
                val created = OrderRecord(
                    orderId = result.orderId,
                    date = "Just now",
                    customerName = s.savedAddress.fullName,
                    phone = s.savedAddress.phone,
                    email = email,
                    shippingAddress = s.savedAddress.toFormattedString(),
                    itemsSummary = s.cart.joinToString(", ") { "${it.product.title} x${it.quantity}" },
                    total = result.totalAmount,
                    paymentMethod = paymentMethodLabel,
                    status = "Pending",
                    estimatedDelivery = etd,
                    deliveryOtp = result.deliveryOtp
                )
                localStore.saveCartRefs(emptyList())
                _uiState.update {
                    it.copy(
                        cart = emptyList(),
                        appliedCoupon = null,
                        useCoinsAtCheckout = false,
                        lastPlacedOrder = created,
                        pendingOnlineOrderId = null,
                        pendingPaymentRedirectUrl = null
                    )
                }
                StoreNotificationHelper.postOrderNotification(
                    context = getApplication(),
                    notificationId = abs(created.orderId.hashCode()),
                    title = "Order Placed #${created.orderId}",
                    body = "Your order for ₹${created.total} is received." +
                        if (created.deliveryOtp.isNotBlank()) " Delivery OTP: ${created.deliveryOtp}" else "",
                    orderId = created.orderId
                )
                _notices.tryEmit(UiNotice.Success("Order #${created.orderId} placed!"))
                if (s.user.isLoggedIn) refreshOrders(silent = true)
            }
        }
    }

    fun verifyPendingOnlinePayment() {
        val orderId = _uiState.value.pendingOnlineOrderId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isPlacingOrder = true) }
            val res = repo.verifyOnlinePayment(orderId)
            _uiState.update { it.copy(isPlacingOrder = false) }
            if (res.success) {
                localStore.saveCartRefs(emptyList())
                _uiState.update {
                    it.copy(
                        cart = emptyList(),
                        appliedCoupon = null,
                        useCoinsAtCheckout = false,
                        pendingOnlineOrderId = null,
                        pendingPaymentRedirectUrl = null,
                        lastPlacedOrder = OrderRecord(
                            orderId = res.orderId,
                            date = "Just now",
                            customerName = it.savedAddress.fullName,
                            phone = it.savedAddress.phone,
                            shippingAddress = it.savedAddress.toFormattedString(),
                            itemsSummary = "Prepaid Order",
                            total = it.payableTotal,
                            paymentMethod = "PhonePe Online",
                            status = "Confirmed",
                            deliveryOtp = res.deliveryOtp
                        )
                    )
                }
                StoreNotificationHelper.postOrderNotification(
                    context = getApplication(),
                    notificationId = abs(res.orderId.hashCode()),
                    title = "Payment Verified #${res.orderId}",
                    body = if (res.deliveryOtp.isNotBlank()) "Prepaid Delivery OTP: ${res.deliveryOtp}" else "Order confirmed!",
                    orderId = res.orderId
                )
                _notices.tryEmit(UiNotice.Success("Payment confirmed! Order #${res.orderId}"))
            } else {
                _notices.tryEmit(UiNotice.Error(res.message.ifBlank { "Payment not completed yet." }))
            }
        }
    }

    fun dismissOrderSuccess() {
        _uiState.update { it.copy(lastPlacedOrder = null, checkoutStep = CheckoutStep.ADDRESS) }
    }

    // Auth Flows
    fun sendMobileOtp(phone: String) {
        val digits = phone.filter { it.isDigit() }.takeLast(10)
        if (digits.length != 10) {
            _notices.tryEmit(UiNotice.Error("Enter a valid 10-digit mobile number."))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, otpSentMessage = null) }
            val (ok, msg) = repo.sendMobileOtp(digits)
            _uiState.update { it.copy(authBusy = false, otpSentMessage = if (ok) msg else null) }
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
        }
    }

    fun verifyMobileOtpAndLogin(phone: String, otp: String, name: String, referralCode: String) {
        val digits = phone.filter { it.isDigit() }.takeLast(10)
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            val (ok, msg) = repo.verifyMobileOtp(digits, otp)
            if (!ok) {
                _uiState.update { it.copy(authBusy = false) }
                _notices.tryEmit(UiNotice.Error(msg))
                return@launch
            }
            val auth = repo.saveUser(
                email = "",
                name = name.ifBlank { "SelaiBazar Customer" },
                phone = digits,
                provider = "mobile-otp",
                referredBy = referralCode,
                deviceId = _uiState.value.deviceId
            )
            finishLogin(auth)
        }
    }

    fun sendEmailOtp(email: String) {
        if (!email.contains("@") || !email.contains(".")) {
            _notices.tryEmit(UiNotice.Error("Enter a valid email address."))
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, otpSentMessage = null) }
            val (ok, msg) = repo.sendEmailLoginOtp(email)
            _uiState.update { it.copy(authBusy = false, otpSentMessage = if (ok) msg else null) }
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
        }
    }

    fun verifyEmailOtpAndLogin(email: String, otp: String, name: String, referralCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            val (ok, msg) = repo.verifyEmailLoginOtp(email, otp)
            if (!ok) {
                _uiState.update { it.copy(authBusy = false) }
                _notices.tryEmit(UiNotice.Error(msg))
                return@launch
            }
            val auth = repo.saveUser(
                email = email,
                name = name.ifBlank { email.substringBefore("@") },
                phone = "",
                provider = "email-otp",
                referredBy = referralCode,
                deviceId = _uiState.value.deviceId
            )
            finishLogin(auth)
        }
    }

    private suspend fun finishLogin(auth: SelaiBazarRepository.AuthSyncResult) {
        val user = auth.user
        if (!auth.success || user == null) {
            _uiState.update { it.copy(authBusy = false) }
            _notices.tryEmit(UiNotice.Error(auth.message))
            return
        }
        localStore.saveUser(user)
        val mergedWishlist = _uiState.value.wishlist + auth.wishlist
        localStore.saveWishlist(mergedWishlist)
        val addr = if (user.savedAddress.isComplete) user.savedAddress else _uiState.value.savedAddress
        if (addr.isComplete) localStore.saveAddress(addr)

        _uiState.update {
            it.copy(
                authBusy = false,
                otpSentMessage = null,
                user = user,
                savedAddress = addr,
                wishlist = mergedWishlist,
                profileSection = ProfileSection.MENU
            )
        }
        _notices.tryEmit(UiNotice.Success("Welcome, ${user.displayName}!"))
        registerPushSubscriber(if (_uiState.value.notificationPermissionGranted) "granted" else "denied")
        refreshOrders(silent = true)
    }

    fun updateUserProfile(name: String, phone: String, address: SavedAddress) {
        viewModelScope.launch {
            val updated = _uiState.value.user.copy(name = name.trim(), phone = phone.trim(), savedAddress = address)
            localStore.saveUser(updated)
            localStore.saveAddress(address)
            val (ok, msg) = repo.updateProfile(updated)
            _uiState.update { it.copy(user = updated, savedAddress = address) }
            _notices.tryEmit(if (ok) UiNotice.Success("Profile saved!") else UiNotice.Info(msg))
        }
    }

    fun sendProfileEmailVerifyOtp(targetEmail: String) {
        viewModelScope.launch {
            val u = _uiState.value.user
            val (ok, msg) = repo.sendEmailVerifyOtp(targetEmail, u.email, u.phone)
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
        }
    }

    fun verifyProfileEmailOtp(targetEmail: String, otp: String) {
        viewModelScope.launch {
            val u = _uiState.value.user
            val (ok, msg) = repo.verifyEmailVerifyOtp(targetEmail, otp, u.email, u.phone)
            if (ok) {
                val updated = u.copy(email = targetEmail.trim().lowercase())
                localStore.saveUser(updated)
                _uiState.update { it.copy(user = updated) }
            }
            _notices.tryEmit(if (ok) UiNotice.Success("Email verified!") else UiNotice.Error(msg))
        }
    }

    fun onGoogleSignedIn(firebaseUser: FirebaseUser) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true) }
            val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "SelaiBazar Customer"
            val email = firebaseUser.email.orEmpty()
            val phone = firebaseUser.phoneNumber.orEmpty()

            firestoreRepo.upsertUserProfile(displayName = displayName, email = email, phone = phone)
            startFirestoreWishlistSync()

            val auth = repo.saveUser(
                email = email,
                name = displayName,
                phone = phone,
                provider = "google",
                referredBy = "",
                deviceId = _uiState.value.deviceId
            )
            if (auth.success && auth.user != null) {
                finishLogin(auth)
            } else {
                // Keep authenticated Firebase Google session active even if Sheet webhook returns an error
                val localUser = UserProfile(
                    email = email,
                    name = displayName,
                    phone = phone,
                    sessionToken = "FB_${firebaseUser.uid.take(24)}",
                    provider = "google"
                )
                localStore.saveUser(localUser)
                _uiState.update {
                    it.copy(
                        authBusy = false,
                        user = localUser,
                        profileSection = ProfileSection.MENU
                    )
                }
                _notices.tryEmit(UiNotice.Success("Signed in with Google as $displayName"))
            }
        }
    }

    fun cancelFirestoreListeners() {
        firestoreWishlistJob?.cancel()
        firestoreWishlistJob = null
    }

    private fun startFirestoreWishlistSync() {
        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) return
        firestoreWishlistJob?.cancel()
        firestoreWishlistJob = viewModelScope.launch {
            firestoreRepo.observeWishlistIds()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _notices.tryEmit(UiNotice.Error(fsErr?.message ?: "Wishlist cloud sync paused."))
                }
                .collect { remoteIds ->
                    if (remoteIds.isNotEmpty()) {
                        val merged = _uiState.value.wishlist + remoteIds
                        localStore.saveWishlist(merged)
                        _uiState.update { it.copy(wishlist = merged) }
                    }
                }
        }
    }

    fun logout() {
        cancelFirestoreListeners()
        viewModelScope.launch {
            localStore.saveUser(null)
            orderStatusSnapshot = emptyMap()
            localStore.saveOrderStatusSnapshot(emptyMap())
            _uiState.update {
                it.copy(
                    user = UserProfile(),
                    orders = emptyList(),
                    profileSection = ProfileSection.MENU,
                    otpSentMessage = null
                )
            }
            _notices.tryEmit(UiNotice.Info("Signed out"))
        }
    }

    // Orders & Status Auto Notifications
    fun refreshOrders(silent: Boolean = false) {
        val user = _uiState.value.user
        if (!user.isLoggedIn) return
        viewModelScope.launch {
            if (!silent) _uiState.update { it.copy(isOrdersLoading = true) }
            val res = repo.fetchOrders(user)
            if (res.success) {
                // Detect status changes and fire real Android notifications
                val newSnap = mutableMapOf<String, String>()
                res.orders.forEach { o ->
                    newSnap[o.orderId] = o.status
                    val prev = orderStatusSnapshot[o.orderId]
                    if (prev != null && !prev.equals(o.status, ignoreCase = true) && _uiState.value.autoNotificationsEnabled) {
                        val otpPart = if (o.isPrepaid && o.deliveryOtp.isNotBlank() && !o.isDelivered && !o.isCancelled) {
                            " | Delivery OTP: ${o.deliveryOtp}"
                        } else ""
                        StoreNotificationHelper.postOrderNotification(
                            context = getApplication(),
                            notificationId = abs(o.orderId.hashCode()),
                            title = "Order #${o.orderId}: ${o.status}",
                            body = "Your SelaiBazar order is now ${o.status}.$otpPart",
                            orderId = o.orderId
                        )
                    }
                }
                orderStatusSnapshot = newSnap
                localStore.saveOrderStatusSnapshot(newSnap)

                val updatedUser = user.copy(
                    coins = res.coins ?: user.coins,
                    totalSpent = res.totalSpent ?: user.totalSpent,
                    spend60d = res.totalSpent ?: user.spend60d,
                    referralCode = res.referralCode ?: user.referralCode,
                    name = res.name ?: user.name,
                    phone = res.phone ?: user.phone,
                    savedAddress = res.savedAddress?.takeIf { it.isComplete } ?: user.savedAddress
                )
                localStore.saveUser(updatedUser)
                val mergedWl = if (res.wishlist.isNotEmpty()) _uiState.value.wishlist + res.wishlist else _uiState.value.wishlist
                localStore.saveWishlist(mergedWl)

                _uiState.update {
                    it.copy(
                        isOrdersLoading = false,
                        orders = res.orders,
                        user = updatedUser,
                        wishlist = mergedWl
                    )
                }
            } else {
                _uiState.update { it.copy(isOrdersLoading = false) }
            }
        }
    }

    fun cancelOrder(orderId: String, reason: String) {
        viewModelScope.launch {
            val (ok, msg) = repo.cancelOrder(orderId, reason, _uiState.value.user.sessionToken)
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
            if (ok) refreshOrders(silent = false)
        }
    }

    fun submitReturnRequest(
        order: OrderRecord,
        productId: String,
        productTitle: String,
        requestType: String,
        policyDays: Int,
        replacementVariant: String,
        reason: String,
        refundUpi: String,
        photoUris: List<Uri>
    ) {
        viewModelScope.launch {
            val photos = encodeUrisToBase64(photoUris)
            val (ok, msg) = repo.submitReturnRequest(
                orderId = order.orderId,
                productId = productId,
                productTitle = productTitle,
                requestType = requestType,
                policyDays = policyDays,
                replacementVariant = replacementVariant,
                reason = reason,
                email = _uiState.value.user.email.ifBlank { order.email },
                phone = _uiState.value.user.phone.ifBlank { order.phone },
                paymentMethod = order.paymentMethod,
                refundUpi = refundUpi,
                photosBase64 = photos
            )
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
        }
    }

    fun submitReview(
        productId: String,
        orderId: String,
        rating: Int,
        comment: String,
        photoUris: List<Uri>
    ) {
        viewModelScope.launch {
            val u = _uiState.value.user
            val photos = encodeUrisToBase64(photoUris)
            val (ok, msg) = repo.submitReview(
                productId = productId,
                orderId = orderId,
                customerName = u.displayName.ifBlank { "Verified Buyer" },
                email = u.email,
                rating = rating,
                comment = comment,
                photosBase64 = photos
            )
            _notices.tryEmit(if (ok) UiNotice.Success(msg) else UiNotice.Error(msg))
            if (ok) refreshCatalogAndMeta(showSpinner = false)
        }
    }

    fun voteReview(review: ReviewItem, isLike: Boolean) {
        viewModelScope.launch {
            _uiState.update { state ->
                val updated = state.reviews.map { r ->
                    if (r.id == review.id) {
                        if (isLike) r.copy(likes = r.likes + 1) else r.copy(dislikes = r.dislikes + 1)
                    } else r
                }
                state.copy(reviews = updated)
            }
            runCatching { repo.voteReview(review, isLike) }
        }
    }

    fun toggleVideoLike(productId: String) {
        viewModelScope.launch {
            val liked = _uiState.value.likedVideos.toMutableSet()
            val isNowLiked = if (productId in liked) {
                liked.remove(productId); false
            } else {
                liked.add(productId); true
            }
            val currentStats = _uiState.value.videoStats.toMutableMap()
            val old = currentStats[productId] ?: VideoStat()
            currentStats[productId] = old.copy(likes = (old.likes + if (isNowLiked) 1 else -1).coerceAtLeast(0))
            _uiState.update { it.copy(likedVideos = liked, videoStats = currentStats) }
            runCatching { repo.trackVideoEvent(productId, if (isNowLiked) "like" else "unlike") }
        }
    }

    fun trackVideoView(productId: String) {
        viewModelScope.launch {
            val currentStats = _uiState.value.videoStats.toMutableMap()
            val old = currentStats[productId] ?: VideoStat()
            currentStats[productId] = old.copy(views = old.views + 1)
            _uiState.update { it.copy(videoStats = currentStats) }
            runCatching { repo.trackVideoEvent(productId, "view") }
        }
    }

    // Live Chat & Order Support Chat
    fun startNewChatSession() {
        viewModelScope.launch {
            val newId = localStore.getOrCreateChatSessionId(forceNew = true)
            val msgs = listOf(
                ChatMessage(
                    id = "welcome_$newId",
                    sender = "support",
                    text = "Started new session ($newId). How can we help you today?"
                )
            )
            localStore.saveChatHistory(msgs)
            _uiState.update { it.copy(chatSessionId = newId, chatMessages = msgs) }
        }
    }

    fun sendLiveChatMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val userMsg = ChatMessage(id = "u_${System.currentTimeMillis()}", sender = "user", text = clean)
            val replyText = buildContextualSupportReply(clean)
            val botMsg = ChatMessage(id = "s_${System.currentTimeMillis() + 1}", sender = "support", text = replyText)
            val next = _uiState.value.chatMessages + userMsg + botMsg
            localStore.saveChatHistory(next)
            _uiState.update { it.copy(chatMessages = next) }
            val u = _uiState.value.user
            runCatching {
                repo.sendLiveChatBackup(
                    chatId = _uiState.value.chatSessionId,
                    chatType = "App Support",
                    userName = u.displayName.ifBlank { "Guest" },
                    email = u.email,
                    phone = u.phone,
                    message = clean,
                    supportReply = replyText
                )
            }
        }
    }

    fun loadOrderChat(orderId: String) {
        viewModelScope.launch {
            val logs = repo.fetchOrderChatLogs(orderId)
            _uiState.update {
                it.copy(orderChatMessages = it.orderChatMessages + (orderId to logs))
            }
        }
    }

    fun sendOrderChat(orderId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = _uiState.value.orderChatMessages[orderId].orEmpty()
            val next = current + ChatMessage(id = "oc_${System.currentTimeMillis()}", sender = "user", text = clean)
            _uiState.update { it.copy(orderChatMessages = it.orderChatMessages + (orderId to next)) }
            repo.saveOrderChatMessage(orderId, _uiState.value.user.displayName.ifBlank { "Customer" }, clean)
        }
    }

    private fun buildContextualSupportReply(msg: String): String {
        val low = msg.lowercase()
        return when {
            "order" in low || "track" in low || "otp" in low ->
                "Open Profile → My Orders to view live tracking status and your 4-digit Prepaid Delivery OTP. Tap Refresh anytime to sync from our dispatch sheet."
            "ship" in low || "deliver" in low || "pin" in low ->
                "Free shipping starts at ₹499 (and always FREE for local pickup PIN 713142). West Bengal (PIN 70–74) delivers in 2–4 days; Pan-India in 4–7 days."
            "return" in low || "exchange" in low || "refund" in low ->
                "Go to Profile → My Orders → Return / Exchange on any delivered item, attach clear photos via the Photo Picker, and add your UPI ID for refunds."
            "coin" in low || "reward" in low || "refer" in low ->
                "SelaiBazar Coins unlock up to 7% savings (Member 2.5%, Silver 5%, Gold 6%, Diamond 7%) on orders ≥ ₹200. Invite friends for 100 bonus Coins!"
            "payment" in low || "cod" in low || "phonepe" in low || "upi" in low ->
                "We support Cash on Delivery (for eligible products) and Online Prepaid payments. Prepaid orders receive a secure 4-digit Delivery OTP."
            else ->
                "Thanks for reaching out! Your message has been logged to our support team. For urgent assistance, call or WhatsApp +91 86177 69881."
        }
    }

    private suspend fun encodeUrisToBase64(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        val cr = getApplication<Application>().contentResolver
        uris.take(4).mapNotNull { uri ->
            runCatching {
                cr.openInputStream(uri)?.use { stream ->
                    val original = BitmapFactory.decodeStream(stream) ?: return@use null
                    val maxDim = 900
                    val scale = if (original.width > maxDim || original.height > maxDim) {
                        maxDim.toFloat() / maxOf(original.width, original.height).toFloat()
                    } else 1f
                    val resized = if (scale < 1f) {
                        Bitmap.createScaledBitmap(
                            original,
                            (original.width * scale).toInt().coerceAtLeast(1),
                            (original.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else original
                    val baos = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, 72, baos)
                    val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    "data:image/jpeg;base64,$encoded"
                }
            }.getOrNull()
        }
    }
}
