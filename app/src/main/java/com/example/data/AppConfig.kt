package com.example.data

import kotlin.math.min
import kotlin.math.roundToInt

object AppConfig {
    const val STORE_NAME = "SelaiBazar"
    const val STORE_DOMAIN = "https://www.selaibazar.com"
    const val PRODUCTS_SHEET_API =
        "https://script.google.com/macros/s/AKfycbyc3aSSLnNimu4_APrp1QUaEyWl7ZVK75YGpbsV38OovG75vOtuWdHVNjvt0JCrrd01Tw/exec"
    const val MAIN_WEBHOOK_URL =
        "https://script.google.com/macros/s/AKfycbzh5jKFaHbWuND9NSMi2kGS4ve1rqGSODkEuVmrgOJFt4z6XeFaUeVl0dPRWRVM_5SBHQ/exec"
    const val BLOGGER_FEED_URL =
        "https://www.selaibazar.com/feeds/posts/default?alt=json&max-results=150"
    const val PINCODE_API_BASE = "https://api.postalpincode.in/pincode/"

    const val SUPPORT_WHATSAPP = "918617769881"
    const val SUPPORT_EMAIL = "support@selaibazar.com"
    const val LOCAL_PICKUP_PIN = "713142"
    const val FREE_SHIPPING_THRESHOLD = 499
    const val DEFAULT_SHIPPING_FEE = 49
    const val MIN_COINS_ORDER_AMOUNT = 200
    const val SIGNUP_BONUS_COINS = 10
    const val REFERRAL_BONUS_COINS = 100

    // Firebase project identifier (reference only; never embed private keys)
    const val FIREBASE_PROJECT_ID = "selaibazar-1232f"

    private val WB_PREFIXES = setOf("70", "71", "72", "73", "74")

    fun isWestBengalPin(pin: String): Boolean {
        val clean = pin.filter { it.isDigit() }
        return clean.length == 6 && clean.take(2) in WB_PREFIXES
    }

    fun isPinValid(pin: String): Boolean =
        pin.filter { it.isDigit() }.length == 6

    fun normalizeImageUrl(raw: String?): String {
        val url = raw?.trim().orEmpty()
        if (url.isEmpty()) return ""
        val drivePatterns = listOf(
            Regex("""/file/d/([a-zA-Z0-9_-]+)"""),
            Regex("""[?&]id=([a-zA-Z0-9_-]+)"""),
            Regex("""/d/([a-zA-Z0-9_-]+)""")
        )
        if (url.contains("drive.google.com") || url.contains("docs.google.com")) {
            for (pattern in drivePatterns) {
                val match = pattern.find(url)
                if (match != null) {
                    val fileId = match.groupValues[1]
                    return "https://lh3.googleusercontent.com/d/$fileId"
                }
            }
        }
        return if (url.startsWith("//")) "https:$url" else url
    }

    fun resolveTier(spend60d: Double): CoinsTier {
        return when {
            spend60d >= 7000.0 -> CoinsTier(
                name = "Diamond",
                percent = 7.0,
                maxPerOrder = 35,
                nextTarget = null,
                nextName = null,
                progress = 1f
            )
            spend60d >= 3500.0 -> CoinsTier(
                name = "Gold",
                percent = 6.0,
                maxPerOrder = 25,
                nextTarget = 7000,
                nextName = "Diamond",
                progress = ((spend60d - 3500.0) / 3500.0).toFloat().coerceIn(0f, 1f)
            )
            spend60d >= 1500.0 -> CoinsTier(
                name = "Silver",
                percent = 5.0,
                maxPerOrder = 15,
                nextTarget = 3500,
                nextName = "Gold",
                progress = ((spend60d - 1500.0) / 2000.0).toFloat().coerceIn(0f, 1f)
            )
            else -> CoinsTier(
                name = "Member",
                percent = 2.5,
                maxPerOrder = 10,
                nextTarget = 1500,
                nextName = "Silver",
                progress = (spend60d / 1500.0).toFloat().coerceIn(0f, 1f)
            )
        }
    }

    fun maxRedeemableCoins(subtotal: Int, userCoins: Int, spend60d: Double): Int {
        if (subtotal < MIN_COINS_ORDER_AMOUNT || userCoins <= 0) return 0
        val tier = resolveTier(spend60d)
        val byPercent = (subtotal * tier.percent / 100.0).roundToInt()
        return min(userCoins, min(byPercent, tier.maxPerOrder)).coerceAtLeast(0)
    }

    fun checkDeliveryZone(product: Product, pin: String): Boolean {
        val clean = pin.filter { it.isDigit() }
        if (clean.length != 6) return true
        return when (product.deliveryZone.lowercase()) {
            "wb" -> isWestBengalPin(clean)
            "custom" -> {
                if (product.allowedPincodes.isEmpty()) true
                else product.allowedPincodes.any { it.trim() == clean }
            }
            else -> true
        }
    }

    fun calculateShippingFee(items: List<CartItem>, pin: String, subtotal: Int): Int {
        if (items.isEmpty()) return 0
        val cleanPin = pin.filter { it.isDigit() }
        if (cleanPin == LOCAL_PICKUP_PIN) return 0
        if (subtotal >= FREE_SHIPPING_THRESHOLD) return 0

        val isWb = isWestBengalPin(cleanPin)
        var maxCustomShip: Int? = null
        items.forEach { item ->
            val p = item.product
            val fee = if (isWb) p.shipWb else p.shipOut
            if (fee != null && fee >= 0) {
                if (maxCustomShip == null || fee > maxCustomShip!!) {
                    maxCustomShip = fee
                }
            }
        }
        return maxCustomShip ?: DEFAULT_SHIPPING_FEE
    }

    fun calculateIncludedGst(items: List<CartItem>): Double {
        var total = 0.0
        items.forEach { item ->
            val rate = item.product.gst
            if (rate > 0.0) {
                val lineAmt = (item.unitPrice * item.quantity).toDouble()
                total += lineAmt - (lineAmt / (1.0 + rate / 100.0))
            }
        }
        return total
    }

    fun discountPercent(price: Int, oldPrice: Int): Int {
        if (oldPrice <= price || oldPrice <= 0) return 0
        return (((oldPrice - price).toFloat() / oldPrice.toFloat()) * 100f).roundToInt()
    }

    val STATIC_POLICIES: Map<String, Pair<String, String>> = mapOf(
        "about" to (
            "About SelaiBazar" to
                "SelaiBazar is your trusted online destination for tailoring supplies, threads, laces, sewing tools, embroidery essentials, and boutique fashion accessories across India. Every order is carefully inspected, packed in our West Bengal warehouse, and shipped with live tracking."
            ),
        "shipping" to (
            "Shipping Policy" to
                "• Free shipping on orders of ₹499 and above.\n• Local pickup PIN 713142 always enjoys ₹0 delivery fee.\n• Standard delivery takes 2–4 business days in West Bengal (PIN 70–74) and 4–7 business days across India.\n• Prepaid orders include a secure 4-digit Delivery OTP sent to your app and email."
            ),
        "returns" to (
            "Return & Exchange Policy" to
                "• Return or exchange eligibility depends on each product's policy window (shown on the product page).\n• Submit requests directly from My Orders with clear product photos.\n• For prepaid/COD refunds, enter your verified UPI ID inside the Return Request form."
            ),
        "privacy" to (
            "Privacy Policy" to
                "• Your phone number, email, and saved address are used strictly for order fulfillment, OTP verification, and delivery notifications.\n• We never sell or share customer data with third-party advertisers.\n• You can sign out or request data deletion anytime via support@selaibazar.com."
            ),
        "terms" to (
            "Terms & Conditions" to
                "• Prices shown on SelaiBazar are inclusive of applicable GST.\n• SelaiBazar Coins are non-transferable rewards redeemable on orders of ₹200+.\n• Bulk/minimum order quantities apply where indicated on individual products."
            ),
        "contact" to (
            "Contact & Support" to
                "• WhatsApp / Call: +91 86177 69881\n• Email: support@selaibazar.com\n• Hours: Mon – Sat, 9:30 AM – 7:30 PM IST\n• Warehouse: West Bengal (Local Pickup PIN 713142)"
            )
    )
}
