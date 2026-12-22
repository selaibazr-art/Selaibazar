package com.example.data

import androidx.compose.runtime.Immutable

@Immutable
data class ColorVariant(
    val name: String,
    val hex: String = "",
    val img: String = "",
    val images: List<String> = emptyList(),
    val stock: Int = 99,
    val sizeStocks: Map<String, Int> = emptyMap()
)

@Immutable
data class SpecItem(
    val k: String,
    val v: String
)

@Immutable
data class ReturnPolicy(
    val mode: String = "return",
    val days: Int = 7
) {
    val label: String
        get() = when {
            days <= 0 || mode.equals("none", ignoreCase = true) || mode.equals("no", ignoreCase = true) ->
                "Non-Returnable"
            mode.equals("exchange", ignoreCase = true) -> "$days-Day Exchange"
            else -> "$days-Day Return"
        }

    val isReturnable: Boolean
        get() = days > 0 && !mode.equals("none", ignoreCase = true) && !mode.equals("no", ignoreCase = true)
}

@Immutable
data class Product(
    val id: String,
    val slug: String = "",
    val postUrl: String = "",
    val title: String,
    val brand: String = "SelaiBazar",
    val category: String = "Essentials",
    val keywords: String = "",
    val video: String = "",
    val price: Int,
    val oldPrice: Int = 0,
    val stock: Int = 50,
    val minQty: Int = 1,
    val hsn: String = "",
    val gst: Double = 0.0,
    val codAllowed: Boolean = true,
    val deliveryZone: String = "all",
    val allowedPincodes: List<String> = emptyList(),
    val shipWb: Int? = null,
    val shipOut: Int? = null,
    val weight: Double = 0.25,
    val length: Double = 10.0,
    val width: Double = 10.0,
    val height: Double = 5.0,
    val returnPolicy: ReturnPolicy = ReturnPolicy(),
    val sizeChart: String = "",
    val inTheBox: String = "",
    val images: List<String> = emptyList(),
    val colors: List<ColorVariant> = emptyList(),
    val sizes: List<String> = emptyList(),
    val sizePrices: Map<String, Int> = emptyMap(),
    val specs: List<SpecItem> = emptyList(),
    val mfgInfo: List<SpecItem> = emptyList(),
    val description: String = "",
    val soldCount: Int = 0,
    val avgRating: Double = 0.0,
    val reviewCount: Int = 0
) {
    val primaryImage: String
        get() = images.firstOrNull { it.isNotBlank() }
            ?: colors.firstOrNull { it.img.isNotBlank() }?.img
            ?: ""

    val discountPct: Int
        get() = AppConfig.discountPercent(price, oldPrice)

    val isOutOfStock: Boolean
        get() = stock <= 0

    fun unitPriceFor(size: String): Int {
        if (size.isNotBlank()) {
            sizePrices[size]?.let { if (it > 0) return it }
            sizePrices.entries.firstOrNull { it.key.equals(size, ignoreCase = true) }?.value?.let {
                if (it > 0) return it
            }
        }
        return price
    }

    fun availableStockFor(colorName: String, size: String): Int {
        if (colors.isNotEmpty() && colorName.isNotBlank()) {
            val variant = colors.firstOrNull { it.name.equals(colorName, ignoreCase = true) }
            if (variant != null) {
                if (size.isNotBlank() && variant.sizeStocks.isNotEmpty()) {
                    variant.sizeStocks[size]?.let { return it }
                    variant.sizeStocks.entries.firstOrNull { it.key.equals(size, ignoreCase = true) }
                        ?.let { return it.value }
                }
                return variant.stock
            }
        }
        return stock
    }

    fun displayImagesFor(colorName: String): List<String> {
        if (colorName.isNotBlank()) {
            val variant = colors.firstOrNull { it.name.equals(colorName, ignoreCase = true) }
            if (variant != null) {
                val combined = buildList {
                    addAll(variant.images.filter { it.isNotBlank() })
                    if (variant.img.isNotBlank() && variant.img !in this) add(0, variant.img)
                    images.forEach { if (it.isNotBlank() && it !in this) add(it) }
                }
                if (combined.isNotEmpty()) return combined
            }
        }
        return images.filter { it.isNotBlank() }
    }
}

@Immutable
data class ReviewItem(
    val id: String,
    val productId: String,
    val orderId: String = "",
    val customerName: String,
    val email: String = "",
    val rating: Int,
    val comment: String,
    val date: String = "",
    val photos: List<String> = emptyList(),
    val likes: Int = 0,
    val dislikes: Int = 0
)

@Immutable
data class VideoStat(
    val views: Int = 0,
    val likes: Int = 0
)

@Immutable
data class StoreNotification(
    val id: String,
    val title: String,
    val message: String,
    val type: String = "OFFER",
    val targetId: String = "",
    val date: String = "",
    val imageUrl: String = ""
) {
    val uniqueTag: String
        get() = "${type}_${id}_${title}".take(80)
}

@Immutable
data class CartItem(
    val key: String,
    val product: Product,
    val color: String = "",
    val size: String = "",
    val quantity: Int = 1,
    val unitPrice: Int = product.price
) {
    val lineTotal: Int get() = unitPrice * quantity
    val lineOldTotal: Int get() = (if (product.oldPrice > unitPrice) product.oldPrice else unitPrice) * quantity
}

@Immutable
data class CoinsTier(
    val name: String,
    val percent: Double,
    val maxPerOrder: Int,
    val nextTarget: Int?,
    val nextName: String?,
    val progress: Float
)

@Immutable
data class SavedAddress(
    val fullName: String = "",
    val phone: String = "",
    val houseStreet: String = "",
    val areaLandmark: String = "",
    val city: String = "",
    val state: String = "",
    val pincode: String = ""
) {
    val isComplete: Boolean
        get() = fullName.isNotBlank() &&
            phone.filter { it.isDigit() }.length >= 10 &&
            houseStreet.isNotBlank() &&
            city.isNotBlank() &&
            AppConfig.isPinValid(pincode)

    fun toFormattedString(): String {
        return listOf(houseStreet, areaLandmark, "$city, $state - $pincode")
            .filter { it.isNotBlank() && it != ",  - " }
            .joinToString(", ")
    }
}

@Immutable
data class UserProfile(
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val sessionToken: String = "",
    val coins: Int = 0,
    val totalSpent: Double = 0.0,
    val spend60d: Double = 0.0,
    val referralCode: String = "",
    val promoEnabled: Boolean = true,
    val provider: String = "otp",
    val savedAddress: SavedAddress = SavedAddress()
) {
    val isLoggedIn: Boolean
        get() = (email.isNotBlank() || phone.isNotBlank()) && sessionToken.isNotBlank()

    val displayName: String
        get() = name.ifBlank { phone.ifBlank { email.substringBefore("@") } }

    val tier: CoinsTier
        get() = AppConfig.resolveTier(spend60d)
}

@Immutable
data class OrderStatusEntry(
    val status: String,
    val timestamp: String = "",
    val note: String = ""
)

@Immutable
data class OrderLineItem(
    val productId: String,
    val title: String,
    val image: String = "",
    val color: String = "",
    val size: String = "",
    val quantity: Int = 1,
    val price: Int = 0
)

@Immutable
data class OrderRecord(
    val orderId: String,
    val date: String,
    val customerName: String,
    val phone: String,
    val email: String = "",
    val shippingAddress: String,
    val itemsSummary: String,
    val items: List<OrderLineItem> = emptyList(),
    val total: Int,
    val paymentMethod: String,
    val transactionId: String = "",
    val status: String,
    val estimatedDelivery: String = "",
    val statusHistory: List<OrderStatusEntry> = emptyList(),
    val deliveryOtp: String = "",
    val refundRefId: String = ""
) {
    val isPrepaid: Boolean
        get() = !paymentMethod.contains("COD", ignoreCase = true) &&
            !paymentMethod.contains("Cash", ignoreCase = true)

    val isDelivered: Boolean
        get() = status.contains("delivered", ignoreCase = true)

    val isCancelled: Boolean
        get() = status.contains("cancel", ignoreCase = true)
}

@Immutable
data class ServiceabilityResult(
    val success: Boolean,
    val serviceable: Boolean,
    val etdRange: String = "",
    val etdDate: String = "",
    val courierName: String = "",
    val deliveryWindow: String = "",
    val codAvailable: Boolean = true,
    val message: String = ""
)

@Immutable
data class CouponResult(
    val valid: Boolean,
    val code: String = "",
    val discountAmount: Int = 0,
    val message: String = ""
)

@Immutable
data class PincodeLocation(
    val city: String,
    val state: String,
    val area: String = ""
)

@Immutable
data class ChatMessage(
    val id: String,
    val sender: String, // "user" or "support"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class BottomTab(val label: String) {
    HOME("Home"),
    PLAY("Play"),
    CATEGORIES("Categories"),
    WISHLIST("Wishlist"),
    PROFILE("Profile")
}

sealed class AppRoute {
    data object Home : AppRoute()
    data object Play : AppRoute()
    data object Categories : AppRoute()
    data object Wishlist : AppRoute()
    data object Profile : AppRoute()
    data object Search : AppRoute()
    data class CategoryDetail(val category: String) : AppRoute()
    data object AllBrands : AppRoute()
    data class BrandStore(val brand: String) : AppRoute()
    data object PopularProducts : AppRoute()
    data class ProductDetail(val productId: String) : AppRoute()
    data object Notifications : AppRoute()
    data object CartCheckout : AppRoute()
    data class StaticPolicy(val policyKey: String) : AppRoute()
}

enum class ProfileSection {
    MENU, EDIT_PROFILE, ORDERS, COINS, REFER, LIVE_CHAT, SETTINGS
}

enum class SortOption(val label: String) {
    RELEVANCE("Relevance"),
    PRICE_LOW("Price: Low to High"),
    PRICE_HIGH("Price: High to Low"),
    DISCOUNT("Biggest Discount"),
    TOP_RATED("Top Rated")
}

enum class CheckoutStep {
    ADDRESS, CONFIRM, PAYMENT
}

@Immutable
data class FilterState(
    val sort: SortOption = SortOption.RELEVANCE,
    val category: String = "",
    val brand: String = "",
    val inStockOnly: Boolean = false
)

sealed class UiNotice {
    data class Info(val message: String) : UiNotice()
    data class Success(val message: String) : UiNotice()
    data class Error(val message: String) : UiNotice()
}
