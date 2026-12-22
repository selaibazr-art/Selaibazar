package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SelaiBazarRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val plainTextMediaType = "text/plain; charset=utf-8".toMediaType()

    private suspend fun getJson(url: String): JSONObject? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val body = res.body?.string()?.trim().orEmpty()
                if (body.isEmpty()) return@use null
                if (body.startsWith("[")) {
                    JSONObject().apply { put("items", JSONArray(body)) }
                } else {
                    JSONObject(body)
                }
            }
        }.getOrNull()
    }

    private suspend fun postWebhook(payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        runCatching {
            val body = payload.toString().toRequestBody(plainTextMediaType)
            val req = Request.Builder()
                .url(AppConfig.MAIN_WEBHOOK_URL)
                .post(body)
                .build()
            client.newCall(req).execute().use { res ->
                val raw = res.body?.string()?.trim().orEmpty()
                if (raw.isEmpty()) {
                    JSONObject().put("success", false).put("message", "Empty server response")
                } else if (raw.startsWith("{")) {
                    JSONObject(raw)
                } else {
                    JSONObject().put("success", res.isSuccessful).put("message", raw.take(200))
                }
            }
        }.getOrElse { err ->
            JSONObject()
                .put("success", false)
                .put("message", err.message ?: "Network error. Please check your connection.")
        }
    }

    suspend fun fetchProducts(): Result<List<Product>> {
        val ts = System.currentTimeMillis()
        val sheetUrl = "${AppConfig.PRODUCTS_SHEET_API}?action=get_products&nocache=1&_t=$ts"
        val json = getJson(sheetUrl)
        val parsed = json?.optJSONArray("products")?.let { parseProductsArray(it) }
            ?: json?.optJSONArray("items")?.let { parseProductsArray(it) }
            ?: emptyList()
        if (parsed.isNotEmpty()) {
            return Result.success(parsed)
        }
        // Fallback to Blogger feed if Google Sheet returns empty
        val bloggerJson = getJson(AppConfig.BLOGGER_FEED_URL)
        val fallback = bloggerJson?.let { parseBloggerFeed(it) }.orEmpty()
        return if (fallback.isNotEmpty()) {
            Result.success(fallback)
        } else {
            Result.failure(IllegalStateException("Unable to load products right now. Pull down to retry."))
        }
    }

    data class MetaSyncResult(
        val reviews: List<ReviewItem>,
        val videoStats: Map<String, VideoStat>,
        val soldStock: Map<String, Int>,
        val notifications: List<StoreNotification>,
        val globalPromoEnabled: Boolean,
        val promoBannerNote: String
    )

    suspend fun fetchMetaSync(): MetaSyncResult {
        val json = postWebhook(JSONObject().put("action", "get_reviews"))
        val reviews = parseReviews(json.optJSONArray("reviews"))
        val videoStats = buildMap {
            val vsObj = json.optJSONObject("videoStats")
            vsObj?.keys()?.forEach { key ->
                val v = vsObj.optJSONObject(key)
                if (v != null) {
                    put(key, VideoStat(views = v.optInt("views", 0), likes = v.optInt("likes", 0)))
                }
            }
        }
        val soldStock = buildMap {
            val ssObj = json.optJSONObject("soldStock")
            ssObj?.keys()?.forEach { key -> put(key, ssObj.optInt(key, 0)) }
        }
        val notifications = parseNotifications(json.optJSONArray("notifications"))
        return MetaSyncResult(
            reviews = reviews,
            videoStats = videoStats,
            soldStock = soldStock,
            notifications = notifications,
            globalPromoEnabled = json.optBoolean("globalPromoEnabled", true),
            promoBannerNote = json.optString("promoBannerNote")
        )
    }

    suspend fun fetchNotifications(): List<StoreNotification> {
        val json = postWebhook(JSONObject().put("action", "get_notifications"))
        return parseNotifications(json.optJSONArray("notifications"))
    }

    suspend fun sendMobileOtp(phone: String): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "generateOTP")
                .put("phone", phone.filter { it.isDigit() }.takeLast(10))
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank {
                if (json.optBoolean("success", false)) "OTP sent to +91 $phone" else "Could not send OTP."
            }
    }

    suspend fun verifyMobileOtp(phone: String, otp: String): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "verifyOTP")
                .put("phone", phone.filter { it.isDigit() }.takeLast(10))
                .put("otp", otp.trim())
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank {
                if (json.optBoolean("success", false)) "OTP verified" else "Invalid OTP."
            }
    }

    suspend fun sendEmailLoginOtp(email: String): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "send_direct_email_login_otp")
                .put("email", email.trim().lowercase())
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank {
                if (json.optBoolean("success", false)) "OTP sent to $email" else "Could not send email OTP."
            }
    }

    suspend fun verifyEmailLoginOtp(email: String, otp: String): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "verify_direct_email_login_otp")
                .put("email", email.trim().lowercase())
                .put("otp", otp.trim())
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank {
                if (json.optBoolean("success", false)) "Email verified" else "Invalid OTP."
            }
    }

    suspend fun sendEmailVerifyOtp(
        targetEmail: String,
        accountEmail: String,
        phone: String
    ): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "send_email_verification_otp")
                .put("targetEmail", targetEmail.trim().lowercase())
                .put("accountEmail", accountEmail)
                .put("phone", phone)
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank { "Verification OTP processed." }
    }

    suspend fun verifyEmailVerifyOtp(
        targetEmail: String,
        otp: String,
        accountEmail: String,
        phone: String
    ): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "verify_email_verification_otp")
                .put("targetEmail", targetEmail.trim().lowercase())
                .put("otp", otp.trim())
                .put("accountEmail", accountEmail)
                .put("phone", phone)
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank { "Email verification updated." }
    }

    data class AuthSyncResult(
        val success: Boolean,
        val user: UserProfile?,
        val wishlist: Set<String>,
        val message: String
    )

    suspend fun saveUser(
        email: String,
        name: String,
        phone: String,
        provider: String,
        referredBy: String,
        deviceId: String
    ): AuthSyncResult {
        val json = postWebhook(
            JSONObject()
                .put("action", "save_user")
                .put("email", email.trim().lowercase())
                .put("name", name.trim())
                .put("phone", phone.filter { it.isDigit() }.takeLast(10))
                .put("provider", provider)
                .put("referredBy", referredBy.trim().uppercase())
                .put("deviceId", deviceId)
        )
        if (!json.optBoolean("success", false)) {
            return AuthSyncResult(false, null, emptySet(), json.optString("message", "Sign in failed."))
        }
        val wishlist = parseStringListFlexible(json.opt("wishlist")).toSet()
        val user = UserProfile(
            email = json.optString("email", email),
            name = json.optString("name", name),
            phone = json.optString("phone", phone),
            sessionToken = json.optString("sessionToken"),
            coins = json.optInt("coins", AppConfig.SIGNUP_BONUS_COINS),
            totalSpent = json.optDouble("totalSpent", 0.0),
            spend60d = json.optDouble("spend60d", json.optDouble("totalSpent", 0.0)),
            referralCode = json.optString("referralCode"),
            promoEnabled = json.optBoolean("promoEnabled", true),
            provider = provider,
            savedAddress = parseAddressFlexible(json.opt("savedAddress"))
        )
        return AuthSyncResult(true, user, wishlist, json.optString("message", "Welcome to SelaiBazar!"))
    }

    suspend fun updateProfile(user: UserProfile): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "update_profile")
                .put("email", user.email)
                .put("phone", user.phone)
                .put("name", user.name)
                .put("savedAddress", JSONObject().apply {
                    put("fullName", user.savedAddress.fullName.ifBlank { user.name })
                    put("phone", user.savedAddress.phone.ifBlank { user.phone })
                    put("houseStreet", user.savedAddress.houseStreet)
                    put("areaLandmark", user.savedAddress.areaLandmark)
                    put("city", user.savedAddress.city)
                    put("state", user.savedAddress.state)
                    put("pincode", user.savedAddress.pincode)
                })
                .put("sessionToken", user.sessionToken)
        )
        return json.optBoolean("success", false) to json.optString("message", "Profile update response received.")
    }

    suspend fun syncWishlist(user: UserProfile, wishlistIds: Set<String>) {
        if (!user.isLoggedIn) return
        val arr = JSONArray()
        wishlistIds.forEach { arr.put(it) }
        postWebhook(
            JSONObject()
                .put("action", "SYNC_WISHLIST")
                .put("email", user.email)
                .put("phone", user.phone)
                .put("wishlistData", arr.toString())
                .put("sessionToken", user.sessionToken)
        )
    }

    data class OrdersSyncResult(
        val success: Boolean,
        val orders: List<OrderRecord>,
        val wishlist: Set<String>,
        val coins: Int?,
        val totalSpent: Double?,
        val referralCode: String?,
        val name: String?,
        val phone: String?,
        val savedAddress: SavedAddress?,
        val message: String
    )

    suspend fun fetchOrders(user: UserProfile): OrdersSyncResult {
        val json = postWebhook(
            JSONObject()
                .put("action", "get_orders")
                .put("email", user.email)
                .put("phone", user.phone)
                .put("sessionToken", user.sessionToken)
        )
        val success = json.optBoolean("success", false)
        val orders = parseOrders(json.optJSONArray("orders"))
        return OrdersSyncResult(
            success = success,
            orders = orders,
            wishlist = parseStringListFlexible(json.opt("wishlist")).toSet(),
            coins = if (json.has("coins")) json.optInt("coins") else null,
            totalSpent = if (json.has("totalSpent")) json.optDouble("totalSpent") else null,
            referralCode = json.optString("referralCode").takeIf { it.isNotBlank() },
            name = json.optString("name").takeIf { it.isNotBlank() },
            phone = json.optString("phone").takeIf { it.isNotBlank() },
            savedAddress = json.opt("savedAddress")?.let { parseAddressFlexible(it) },
            message = json.optString("message")
        )
    }

    suspend fun checkServiceability(pincode: String, weight: Double, cod: Boolean): ServiceabilityResult {
        val json = postWebhook(
            JSONObject()
                .put("action", "check_serviceability")
                .put("pincode", pincode.filter { it.isDigit() }.take(6))
                .put("weight", weight.coerceAtLeast(0.1))
                .put("cod", if (cod) 1 else 0)
        )
        return ServiceabilityResult(
            success = json.optBoolean("success", false),
            serviceable = json.optBoolean("serviceable", false),
            etdRange = json.optString("etdRange"),
            etdDate = json.optString("etdDate"),
            courierName = json.optString("courierName"),
            deliveryWindow = json.optString("deliveryWindow"),
            codAvailable = json.optBoolean("codAvailable", true),
            message = json.optString("message")
        )
    }

    suspend fun lookupPincodeLocation(pincode: String): PincodeLocation? {
        val clean = pincode.filter { it.isDigit() }.take(6)
        if (clean.length != 6) return null
        val json = getJson("${AppConfig.PINCODE_API_BASE}$clean") ?: return null
        val arr = json.optJSONArray("items") ?: return null
        val first = arr.optJSONObject(0) ?: return null
        if (!first.optString("Status").equals("Success", ignoreCase = true)) return null
        val offices = first.optJSONArray("PostOffice") ?: return null
        val office = offices.optJSONObject(0) ?: return null
        val city = office.optString("District").ifBlank { office.optString("Block") }
        val state = office.optString("State")
        val area = office.optString("Name")
        return if (city.isNotBlank() || state.isNotBlank()) {
            PincodeLocation(city = city, state = state, area = area)
        } else null
    }

    suspend fun validateCoupon(code: String, subtotal: Int, email: String): CouponResult {
        val json = postWebhook(
            JSONObject()
                .put("action", "validate_coupon")
                .put("code", code.trim().uppercase())
                .put("subtotal", subtotal)
                .put("email", email)
        )
        val valid = json.optBoolean("valid", false) || json.optBoolean("success", false)
        val discount = json.optInt("discount", json.optInt("discountAmount", 0))
        return CouponResult(
            valid = valid && discount > 0,
            code = code.trim().uppercase(),
            discountAmount = discount,
            message = json.optString("message").ifBlank {
                if (valid && discount > 0) "Coupon applied! Saved ₹$discount" else "Invalid or expired coupon."
            }
        )
    }

    data class PlaceOrderResult(
        val success: Boolean,
        val orderId: String,
        val totalAmount: Int,
        val deliveryOtp: String,
        val redirectUrl: String,
        val message: String
    )

    suspend fun placeOrder(
        orderId: String,
        customerName: String,
        phone: String,
        email: String,
        shippingAddress: String,
        items: List<CartItem>,
        subtotal: Int,
        shippingFee: Int,
        couponCode: String,
        couponDiscount: Int,
        coinsUsed: Int,
        gstAmount: Double,
        totalAmount: Int,
        paymentMethod: String,
        estimatedDelivery: String,
        sessionToken: String,
        isOnlinePayment: Boolean
    ): PlaceOrderResult {
        val itemsSummary = items.joinToString(" | ") { item ->
            val variant = listOf(item.color, item.size).filter { it.isNotBlank() }.joinToString("/")
            val vText = if (variant.isNotBlank()) " ($variant)" else ""
            "${item.product.title}$vText x${item.quantity}"
        }
        val itemsData = JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.product.id)
                    put("productId", item.product.id)
                    put("title", item.product.title)
                    put("image", item.product.primaryImage)
                    put("color", item.color)
                    put("size", item.size)
                    put("qty", item.quantity)
                    put("quantity", item.quantity)
                    put("price", item.unitPrice)
                })
            }
        }
        val action = if (isOnlinePayment) "initiate_phonepe_payment" else "ORDER"
        val json = postWebhook(
            JSONObject()
                .put("action", action)
                .put("orderId", orderId)
                .put("customerName", customerName.trim())
                .put("phone", phone.filter { it.isDigit() }.takeLast(10))
                .put("email", email.trim())
                .put("shippingAddress", shippingAddress.trim())
                .put("orderedItems", itemsSummary)
                .put("subtotal", subtotal)
                .put("shippingFee", shippingFee)
                .put("couponCode", couponCode)
                .put("couponDiscount", couponDiscount)
                .put("coinsUsed", coinsUsed)
                .put("gstAmount", "%.2f".format(gstAmount))
                .put("totalAmount", totalAmount)
                .put("paymentMethod", paymentMethod)
                .put("status", if (isOnlinePayment) "Payment Pending" else "Pending")
                .put("itemsData", itemsData.toString())
                .put("estimatedDelivery", estimatedDelivery)
                .put("sessionToken", sessionToken)
        )
        return PlaceOrderResult(
            success = json.optBoolean("success", false),
            orderId = json.optString("orderId", orderId),
            totalAmount = json.optInt("totalAmount", totalAmount),
            deliveryOtp = json.optString("deliveryOtp"),
            redirectUrl = json.optString("redirectUrl"),
            message = json.optString("message").ifBlank {
                if (json.optBoolean("success", false)) "Order placed successfully!" else "Could not place order."
            }
        )
    }

    suspend fun verifyOnlinePayment(orderId: String): PlaceOrderResult {
        val json = postWebhook(
            JSONObject()
                .put("action", "verify_phonepe_payment")
                .put("orderId", orderId)
        )
        return PlaceOrderResult(
            success = json.optBoolean("success", false),
            orderId = json.optString("orderId", orderId),
            totalAmount = json.optInt("totalAmount", 0),
            deliveryOtp = json.optString("deliveryOtp"),
            redirectUrl = "",
            message = json.optString("message")
        )
    }

    suspend fun cancelOrder(orderId: String, reason: String, sessionToken: String): Pair<Boolean, String> {
        val json = postWebhook(
            JSONObject()
                .put("action", "CANCEL_ORDER")
                .put("orderId", orderId)
                .put("reason", reason.trim())
                .put("sessionToken", sessionToken)
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank { "Order cancellation processed." }
    }

    suspend fun submitReturnRequest(
        orderId: String,
        productId: String,
        productTitle: String,
        requestType: String,
        policyDays: Int,
        replacementVariant: String,
        reason: String,
        email: String,
        phone: String,
        paymentMethod: String,
        refundUpi: String,
        photosBase64: List<String>
    ): Pair<Boolean, String> {
        val photosArr = JSONArray()
        photosBase64.forEach { photosArr.put(it) }
        val json = postWebhook(
            JSONObject()
                .put("action", "CREATE_RETURN_REQUEST")
                .put("orderId", orderId)
                .put("productId", productId)
                .put("productTitle", productTitle)
                .put("requestType", requestType)
                .put("policyDays", policyDays)
                .put("replacementVariant", replacementVariant)
                .put("reason", reason.trim())
                .put("email", email)
                .put("phone", phone)
                .put("paymentMethod", paymentMethod)
                .put("refundUpi", refundUpi.trim())
                .put("photos", photosArr)
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank { "$requestType request submitted." }
    }

    suspend fun submitReview(
        productId: String,
        orderId: String,
        customerName: String,
        email: String,
        rating: Int,
        comment: String,
        photosBase64: List<String>
    ): Pair<Boolean, String> {
        val photosArr = JSONArray()
        photosBase64.forEach { photosArr.put(it) }
        val json = postWebhook(
            JSONObject()
                .put("action", "REVIEW")
                .put("productId", productId)
                .put("orderId", orderId)
                .put("customerName", customerName)
                .put("email", email)
                .put("rating", rating.coerceIn(1, 5))
                .put("comment", comment.trim())
                .put("photos", photosArr)
        )
        return json.optBoolean("success", false) to
            json.optString("message").ifBlank { "Thank you for your review!" }
    }

    suspend fun voteReview(review: ReviewItem, isLike: Boolean) {
        postWebhook(
            JSONObject()
                .put("action", if (isLike) "LIKE_REVIEW" else "DISLIKE_REVIEW")
                .put("reviewId", review.id)
                .put("productId", review.productId)
                .put("orderId", review.orderId)
                .put("reviewerEmail", review.email)
                .put("delta", 1)
        )
    }

    suspend fun trackVideoEvent(productId: String, eventType: String) {
        postWebhook(
            JSONObject()
                .put("action", "track_video_event")
                .put("productId", productId)
                .put("eventType", eventType)
        )
    }

    suspend fun trackProductView(product: Product) {
        postWebhook(
            JSONObject()
                .put("action", "TRACK_PRODUCT_VIEW")
                .put("productId", product.id)
                .put("title", product.title)
                .put("category", product.category)
        )
    }

    suspend fun sendLiveChatBackup(
        chatId: String,
        chatType: String,
        userName: String,
        email: String,
        phone: String,
        message: String,
        supportReply: String
    ) {
        postWebhook(
            JSONObject()
                .put("action", "LIVE_CHAT_BACKUP")
                .put("chatId", chatId)
                .put("chatType", chatType)
                .put("userName", userName)
                .put("email", email)
                .put("phone", phone)
                .put("userMessage", message)
                .put("supportReply", supportReply)
        )
    }

    suspend fun fetchOrderChatLogs(orderId: String): List<ChatMessage> {
        val json = postWebhook(
            JSONObject()
                .put("action", "get_chat_logs")
                .put("orderId", orderId)
        )
        val arr = json.optJSONArray("logs") ?: json.optJSONArray("messages") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val senderRaw = o.optString("sender", "Customer")
                add(
                    ChatMessage(
                        id = "${orderId}_$i",
                        sender = if (senderRaw.contains("admin", true) || senderRaw.contains("support", true)) "support" else "user",
                        text = o.optString("message"),
                        timestamp = System.currentTimeMillis() + i
                    )
                )
            }
        }
    }

    suspend fun saveOrderChatMessage(orderId: String, userName: String, message: String) {
        postWebhook(
            JSONObject()
                .put("action", "save_chat_log")
                .put("orderId", orderId)
                .put("user", userName)
                .put("sender", "Customer")
                .put("message", message)
        )
    }

    suspend fun registerPushSubscriber(
        name: String,
        email: String,
        phone: String,
        deviceId: String,
        permissionStatus: String,
        topCategory: String,
        recentKeywords: String,
        wishlistIds: Set<String>
    ) {
        val wlArr = JSONArray()
        wishlistIds.forEach { wlArr.put(it) }
        postWebhook(
            JSONObject()
                .put("action", "register_push_subscriber")
                .put("name", name)
                .put("email", email)
                .put("phone", phone)
                .put("deviceId", deviceId)
                .put("platform", "android-app")
                .put("fcmToken", "")
                .put("permissionStatus", permissionStatus)
                .put("topCategory", topCategory)
                .put("recentKeywords", recentKeywords)
                .put("wishlistData", wlArr.toString())
        )
    }

    private fun parseProductsArray(arr: JSONArray): List<Product> = buildList {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id").ifBlank { o.optString("slug") }.ifBlank { "p_$i" }
            val title = o.optString("title").ifBlank { o.optString("name") }
            if (title.isBlank()) continue
            val price = o.optDouble("price", o.optDouble("sellingPrice", 0.0)).toInt()
            val oldPrice = o.optDouble("oldPrice", o.optDouble("mrp", 0.0)).toInt()

            val images = parseStringListFlexible(o.opt("images"))
                .map { AppConfig.normalizeImageUrl(it) }
                .filter { it.isNotBlank() }

            val colors = buildList {
                val cArr = o.optJSONArray("colors")
                if (cArr != null) {
                    for (j in 0 until cArr.length()) {
                        val co = cArr.optJSONObject(j) ?: continue
                        val cName = co.optString("name")
                        if (cName.isBlank()) continue
                        val cImgs = parseStringListFlexible(co.opt("images"))
                            .map { AppConfig.normalizeImageUrl(it) }
                            .filter { it.isNotBlank() }
                        val sizeStocks = buildMap {
                            val ss = co.optJSONObject("sizeStocks")
                            ss?.keys()?.forEach { k -> put(k, ss.optInt(k, 0)) }
                        }
                        add(
                            ColorVariant(
                                name = cName,
                                hex = co.optString("hex"),
                                img = AppConfig.normalizeImageUrl(co.optString("img")),
                                images = cImgs,
                                stock = co.optInt("stock", o.optInt("stock", 25)),
                                sizeStocks = sizeStocks
                            )
                        )
                    }
                }
            }

            val sizePrices = buildMap {
                val sp = o.optJSONObject("sizePrices")
                sp?.keys()?.forEach { k -> put(k, sp.optDouble(k, 0.0).toInt()) }
            }

            val specs = parseSpecsArray(o.optJSONArray("specs"))
            val mfgInfo = parseSpecsArray(o.optJSONArray("mfgInfo"))
            val rpObj = o.optJSONObject("returnPolicy")
            val returnPolicy = ReturnPolicy(
                mode = rpObj?.optString("mode", "return") ?: "return",
                days = rpObj?.optInt("days", 7) ?: 7
            )

            add(
                Product(
                    id = id,
                    slug = o.optString("slug"),
                    postUrl = o.optString("postUrl"),
                    title = title,
                    brand = o.optString("brand").ifBlank { "SelaiBazar" },
                    category = o.optString("category").ifBlank { "Essentials" },
                    keywords = o.optString("keywords"),
                    video = AppConfig.normalizeImageUrl(o.optString("video")),
                    price = price.coerceAtLeast(1),
                    oldPrice = oldPrice,
                    stock = o.optInt("stock", 25),
                    minQty = o.optInt("minQty", 1).coerceAtLeast(1),
                    hsn = o.optString("hsn"),
                    gst = o.optDouble("gst", 0.0),
                    codAllowed = o.optBoolean("codAllowed", true),
                    deliveryZone = o.optString("deliveryZone", "all"),
                    allowedPincodes = parseStringListFlexible(o.opt("allowedPincodes")),
                    shipWb = if (o.has("shipWb") && !o.isNull("shipWb")) o.optInt("shipWb") else null,
                    shipOut = if (o.has("shipOut") && !o.isNull("shipOut")) o.optInt("shipOut") else null,
                    weight = o.optDouble("weight", 0.25).coerceAtLeast(0.05),
                    length = o.optDouble("length", 10.0),
                    width = o.optDouble("width", 10.0),
                    height = o.optDouble("height", 5.0),
                    returnPolicy = returnPolicy,
                    sizeChart = o.optString("sizeChart"),
                    inTheBox = o.optString("inTheBox"),
                    images = images,
                    colors = colors,
                    sizes = parseStringListFlexible(o.opt("sizes")),
                    sizePrices = sizePrices,
                    specs = specs,
                    mfgInfo = mfgInfo,
                    description = o.optString("description")
                        .replace(Regex("<[^>]*>"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                )
            )
        }
    }

    private fun parseBloggerFeed(root: JSONObject): List<Product> {
        val entries = root.optJSONObject("feed")?.optJSONArray("entry") ?: return emptyList()
        return buildList {
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val title = e.optJSONObject("title")?.optString("\$t").orEmpty().trim()
                if (title.isBlank()) continue
                val html = e.optJSONObject("content")?.optString("\$t").orEmpty()
                val imgMatch = Regex("""src=["'](https?://[^"']+)["']""").find(html)
                val img = AppConfig.normalizeImageUrl(imgMatch?.groupValues?.get(1))
                val priceMatch = Regex("""(?:₹|Rs\.?)\s*([0-9]+(?:\.[0-9]+)?)""").find(html)
                val price = priceMatch?.groupValues?.get(1)?.toDoubleOrNull()?.toInt() ?: 199
                val category = e.optJSONArray("category")?.optJSONObject(0)?.optString("term")
                    ?.ifBlank { "Essentials" } ?: "Essentials"
                val idRaw = e.optJSONObject("id")?.optString("\$t").orEmpty()
                val id = idRaw.substringAfterLast("post-").ifBlank { "blog_$i" }
                add(
                    Product(
                        id = id,
                        title = title,
                        category = category,
                        price = price,
                        oldPrice = (price * 1.25).toInt(),
                        images = if (img.isNotBlank()) listOf(img) else emptyList(),
                        description = html.replace(Regex("<[^>]*>"), " ")
                            .replace(Regex("\\s+"), " ").trim().take(400)
                    )
                )
            }
        }
    }

    private fun parseReviews(arr: JSONArray?): List<ReviewItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val pid = o.optString("productId")
                if (pid.isBlank()) continue
                add(
                    ReviewItem(
                        id = o.optString("id").ifBlank { o.optString("reviewId", "rev_$i") },
                        productId = pid,
                        orderId = o.optString("orderId"),
                        customerName = o.optString("customerName", "Customer").ifBlank { "Customer" },
                        email = o.optString("email"),
                        rating = o.optInt("rating", 5).coerceIn(1, 5),
                        comment = o.optString("comment"),
                        date = o.optString("date"),
                        photos = parseStringListFlexible(o.opt("photos")).map { AppConfig.normalizeImageUrl(it) },
                        likes = o.optInt("likes", 0),
                        dislikes = o.optInt("dislikes", 0)
                    )
                )
            }
        }
    }

    private fun parseNotifications(arr: JSONArray?): List<StoreNotification> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title")
                val msg = o.optString("message").ifBlank { o.optString("body") }
                if (title.isBlank() && msg.isBlank()) continue
                add(
                    StoreNotification(
                        id = o.optString("id").ifBlank { "n_$i" },
                        title = title.ifBlank { "SelaiBazar Update" },
                        message = msg,
                        type = o.optString("type", "OFFER").uppercase(),
                        targetId = o.optString("targetId").ifBlank { o.optString("productId") },
                        date = o.optString("date").ifBlank { o.optString("timestamp") },
                        imageUrl = AppConfig.normalizeImageUrl(o.optString("image").ifBlank { o.optString("imageUrl") })
                    )
                )
            }
        }
    }

    private fun parseOrders(arr: JSONArray?): List<OrderRecord> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("orderId")
                if (id.isBlank()) continue
                val lineItems = parseOrderLineItems(o.opt("itemsData"))
                val history = buildList {
                    val hArr = o.optJSONArray("statusHistory")
                    if (hArr != null) {
                        for (j in 0 until hArr.length()) {
                            val h = hArr.optJSONObject(j) ?: continue
                            add(
                                OrderStatusEntry(
                                    status = h.optString("status"),
                                    timestamp = h.optString("date").ifBlank { h.optString("timestamp") },
                                    note = h.optString("note")
                                )
                            )
                        }
                    }
                }
                add(
                    OrderRecord(
                        orderId = id,
                        date = o.optString("date"),
                        customerName = o.optString("customerName"),
                        phone = o.optString("phone"),
                        email = o.optString("email"),
                        shippingAddress = o.optString("shippingAddress"),
                        itemsSummary = o.optString("items"),
                        items = lineItems,
                        total = o.optDouble("total", 0.0).toInt(),
                        paymentMethod = o.optString("payment", "COD"),
                        transactionId = o.optString("transactionId"),
                        status = o.optString("status", "Pending"),
                        estimatedDelivery = o.optString("estimatedDelivery"),
                        statusHistory = history,
                        deliveryOtp = o.optString("deliveryOtp"),
                        refundRefId = o.optString("refundRefId")
                    )
                )
            }
        }
    }

    private fun parseOrderLineItems(raw: Any?): List<OrderLineItem> {
        val arr = when (raw) {
            is JSONArray -> raw
            is String -> runCatching { JSONArray(raw) }.getOrNull()
            else -> null
        } ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    OrderLineItem(
                        productId = o.optString("id").ifBlank { o.optString("productId") },
                        title = o.optString("title").ifBlank { "Item" },
                        image = AppConfig.normalizeImageUrl(o.optString("image")),
                        color = o.optString("color"),
                        size = o.optString("size"),
                        quantity = o.optInt("qty", o.optInt("quantity", 1)).coerceAtLeast(1),
                        price = o.optDouble("price", 0.0).toInt()
                    )
                )
            }
        }
    }

    private fun parseSpecsArray(arr: JSONArray?): List<SpecItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val k = o.optString("k").ifBlank { o.optString("key") }
                val v = o.optString("v").ifBlank { o.optString("value") }
                if (k.isNotBlank() && v.isNotBlank()) add(SpecItem(k, v))
            }
        }
    }

    private fun parseStringListFlexible(raw: Any?): List<String> = when (raw) {
        is JSONArray -> buildList {
            for (i in 0 until raw.length()) {
                val v = raw.optString(i).trim()
                if (v.isNotEmpty()) add(v)
            }
        }
        is String -> {
            val s = raw.trim()
            if (s.isEmpty()) emptyList()
            else if (s.startsWith("[")) {
                runCatching {
                    val arr = JSONArray(s)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val v = arr.optString(i).trim()
                            if (v.isNotEmpty()) add(v)
                        }
                    }
                }.getOrDefault(emptyList())
            } else {
                s.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            }
        }
        else -> emptyList()
    }

    private fun parseAddressFlexible(raw: Any?): SavedAddress {
        val obj = when (raw) {
            is JSONObject -> raw
            is String -> runCatching { JSONObject(raw) }.getOrNull()
            else -> null
        } ?: return SavedAddress()
        return SavedAddress(
            fullName = obj.optString("fullName"),
            phone = obj.optString("phone"),
            houseStreet = obj.optString("houseStreet").ifBlank { obj.optString("address") },
            areaLandmark = obj.optString("areaLandmark").ifBlank { obj.optString("landmark") },
            city = obj.optString("city"),
            state = obj.optString("state"),
            pincode = obj.optString("pincode")
        )
    }
}
