package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.selaiBazarDataStore by preferencesDataStore(name = "selaibazar_prefs")

class LocalStore(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val USER_JSON = stringPreferencesKey("user_json")
        val CART_JSON = stringPreferencesKey("cart_json")
        val WISHLIST_JSON = stringPreferencesKey("wishlist_json")
        val PINCODE = stringPreferencesKey("pincode")
        val SAVED_ADDRESS_JSON = stringPreferencesKey("saved_address_json")
        val RECENT_VIEWED_JSON = stringPreferencesKey("recent_viewed_json")
        val SEARCH_HISTORY_JSON = stringPreferencesKey("search_history_json")
        val CATEGORY_COUNTS_JSON = stringPreferencesKey("category_counts_json")
        val SEEN_NOTIFS_JSON = stringPreferencesKey("seen_notifs_json")
        val ORDER_STATUS_SNAP_JSON = stringPreferencesKey("order_status_snap_json")
        val DEVICE_ID = stringPreferencesKey("device_id")
        val CHAT_SESSION_ID = stringPreferencesKey("chat_session_id")
        val CHAT_HISTORY_JSON = stringPreferencesKey("chat_history_json")
        val NOTIF_PROMPTED = booleanPreferencesKey("notif_prompted")
        val NOTIF_ENABLED = booleanPreferencesKey("notif_enabled")
    }

    suspend fun getOrCreateDeviceId(): String {
        val prefs = context.selaiBazarDataStore.data.first()
        val existing = prefs[Keys.DEVICE_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = "SB_AND_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        context.selaiBazarDataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun getDarkMode(): Boolean {
        return context.selaiBazarDataStore.data.first()[Keys.DARK_MODE] ?: false
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.selaiBazarDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun getNotifPrompted(): Boolean {
        return context.selaiBazarDataStore.data.first()[Keys.NOTIF_PROMPTED] ?: false
    }

    suspend fun setNotifPrompted(prompted: Boolean) {
        context.selaiBazarDataStore.edit { it[Keys.NOTIF_PROMPTED] = prompted }
    }

    suspend fun getAutoNotifEnabled(): Boolean {
        return context.selaiBazarDataStore.data.first()[Keys.NOTIF_ENABLED] ?: true
    }

    suspend fun setAutoNotifEnabled(enabled: Boolean) {
        context.selaiBazarDataStore.edit { it[Keys.NOTIF_ENABLED] = enabled }
    }

    suspend fun getPincode(): String {
        return context.selaiBazarDataStore.data.first()[Keys.PINCODE].orEmpty()
    }

    suspend fun setPincode(pin: String) {
        context.selaiBazarDataStore.edit { it[Keys.PINCODE] = pin }
    }

    suspend fun saveUser(user: UserProfile?) {
        context.selaiBazarDataStore.edit { prefs ->
            if (user == null || !user.isLoggedIn) {
                prefs.remove(Keys.USER_JSON)
            } else {
                val obj = JSONObject().apply {
                    put("email", user.email)
                    put("name", user.name)
                    put("phone", user.phone)
                    put("sessionToken", user.sessionToken)
                    put("coins", user.coins)
                    put("totalSpent", user.totalSpent)
                    put("spend60d", user.spend60d)
                    put("referralCode", user.referralCode)
                    put("promoEnabled", user.promoEnabled)
                    put("provider", user.provider)
                    put("savedAddress", addressToJson(user.savedAddress))
                }
                prefs[Keys.USER_JSON] = obj.toString()
            }
        }
    }

    suspend fun loadUser(): UserProfile? {
        val raw = context.selaiBazarDataStore.data.first()[Keys.USER_JSON] ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val addr = obj.optJSONObject("savedAddress")?.let { jsonToAddress(it) } ?: SavedAddress()
            UserProfile(
                email = obj.optString("email"),
                name = obj.optString("name"),
                phone = obj.optString("phone"),
                sessionToken = obj.optString("sessionToken"),
                coins = obj.optInt("coins", 0),
                totalSpent = obj.optDouble("totalSpent", 0.0),
                spend60d = obj.optDouble("spend60d", 0.0),
                referralCode = obj.optString("referralCode"),
                promoEnabled = obj.optBoolean("promoEnabled", true),
                provider = obj.optString("provider", "otp"),
                savedAddress = addr
            ).takeIf { it.isLoggedIn }
        }.getOrNull()
    }

    suspend fun saveAddress(address: SavedAddress) {
        context.selaiBazarDataStore.edit { prefs ->
            prefs[Keys.SAVED_ADDRESS_JSON] = addressToJson(address).toString()
        }
    }

    suspend fun loadAddress(): SavedAddress {
        val raw = context.selaiBazarDataStore.data.first()[Keys.SAVED_ADDRESS_JSON]
            ?: return SavedAddress()
        return runCatching { jsonToAddress(JSONObject(raw)) }.getOrDefault(SavedAddress())
    }

    suspend fun saveWishlist(ids: Set<String>) {
        val arr = JSONArray()
        ids.forEach { arr.put(it) }
        context.selaiBazarDataStore.edit { it[Keys.WISHLIST_JSON] = arr.toString() }
    }

    suspend fun loadWishlist(): Set<String> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.WISHLIST_JSON] ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    suspend fun saveCartRefs(items: List<CartItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("key", item.key)
                put("productId", item.product.id)
                put("color", item.color)
                put("size", item.size)
                put("quantity", item.quantity)
                put("unitPrice", item.unitPrice)
                put("title", item.product.title)
                put("image", item.product.primaryImage)
                put("oldPrice", item.product.oldPrice)
            })
        }
        context.selaiBazarDataStore.edit { it[Keys.CART_JSON] = arr.toString() }
    }

    suspend fun loadCartRefs(): List<StoredCartRef> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.CART_JSON] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pid = o.optString("productId")
                    if (pid.isBlank()) continue
                    add(
                        StoredCartRef(
                            key = o.optString("key"),
                            productId = pid,
                            color = o.optString("color"),
                            size = o.optString("size"),
                            quantity = o.optInt("quantity", 1).coerceAtLeast(1),
                            unitPrice = o.optInt("unitPrice", 0),
                            title = o.optString("title"),
                            image = o.optString("image"),
                            oldPrice = o.optInt("oldPrice", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveRecentViewed(items: List<Pair<String, Long>>) {
        val arr = JSONArray()
        items.take(30).forEach { (id, ts) ->
            arr.put(JSONObject().apply {
                put("id", id)
                put("ts", ts)
            })
        }
        context.selaiBazarDataStore.edit { it[Keys.RECENT_VIEWED_JSON] = arr.toString() }
    }

    suspend fun loadRecentViewed(): List<Pair<String, Long>> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.RECENT_VIEWED_JSON]
            ?: return emptyList()
        val cutoff = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id")
                    val ts = o.optLong("ts", 0L)
                    if (id.isNotBlank() && ts >= cutoff) add(id to ts)
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveSearchHistory(terms: List<String>) {
        val arr = JSONArray()
        terms.take(12).forEach { arr.put(it) }
        context.selaiBazarDataStore.edit { it[Keys.SEARCH_HISTORY_JSON] = arr.toString() }
    }

    suspend fun loadSearchHistory(): List<String> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.SEARCH_HISTORY_JSON]
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveCategoryCounts(counts: Map<String, Int>) {
        val obj = JSONObject()
        counts.forEach { (k, v) -> obj.put(k, v) }
        context.selaiBazarDataStore.edit { it[Keys.CATEGORY_COUNTS_JSON] = obj.toString() }
    }

    suspend fun loadCategoryCounts(): Map<String, Int> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.CATEGORY_COUNTS_JSON]
            ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.optInt(k, 0)) }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun saveSeenNotificationTags(tags: Set<String>) {
        val arr = JSONArray()
        tags.take(150).forEach { arr.put(it) }
        context.selaiBazarDataStore.edit { it[Keys.SEEN_NOTIFS_JSON] = arr.toString() }
    }

    suspend fun loadSeenNotificationTags(): Set<String> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.SEEN_NOTIFS_JSON]
            ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }.getOrDefault(emptySet())
    }

    suspend fun saveOrderStatusSnapshot(snapshot: Map<String, String>) {
        val obj = JSONObject()
        snapshot.forEach { (orderId, status) -> obj.put(orderId, status) }
        context.selaiBazarDataStore.edit { it[Keys.ORDER_STATUS_SNAP_JSON] = obj.toString() }
    }

    suspend fun loadOrderStatusSnapshot(): Map<String, String> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.ORDER_STATUS_SNAP_JSON]
            ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap { obj.keys().forEach { k -> put(k, obj.optString(k)) } }
        }.getOrDefault(emptyMap())
    }

    suspend fun getOrCreateChatSessionId(forceNew: Boolean = false): String {
        val prefs = context.selaiBazarDataStore.data.first()
        val existing = prefs[Keys.CHAT_SESSION_ID]
        if (!forceNew && !existing.isNullOrBlank()) return existing
        val created = "CHAT_${System.currentTimeMillis().toString().takeLast(8)}"
        context.selaiBazarDataStore.edit { it[Keys.CHAT_SESSION_ID] = created }
        return created
    }

    suspend fun saveChatHistory(messages: List<ChatMessage>) {
        val arr = JSONArray()
        messages.takeLast(80).forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("sender", m.sender)
                put("text", m.text)
                put("ts", m.timestamp)
            })
        }
        context.selaiBazarDataStore.edit { it[Keys.CHAT_HISTORY_JSON] = arr.toString() }
    }

    suspend fun loadChatHistory(): List<ChatMessage> {
        val raw = context.selaiBazarDataStore.data.first()[Keys.CHAT_HISTORY_JSON]
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ChatMessage(
                            id = o.optString("id"),
                            sender = o.optString("sender"),
                            text = o.optString("text"),
                            timestamp = o.optLong("ts", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun addressToJson(addr: SavedAddress): JSONObject = JSONObject().apply {
        put("fullName", addr.fullName)
        put("phone", addr.phone)
        put("houseStreet", addr.houseStreet)
        put("areaLandmark", addr.areaLandmark)
        put("city", addr.city)
        put("state", addr.state)
        put("pincode", addr.pincode)
    }

    private fun jsonToAddress(o: JSONObject): SavedAddress = SavedAddress(
        fullName = o.optString("fullName"),
        phone = o.optString("phone"),
        houseStreet = o.optString("houseStreet"),
        areaLandmark = o.optString("areaLandmark"),
        city = o.optString("city"),
        state = o.optString("state"),
        pincode = o.optString("pincode")
    )
}

data class StoredCartRef(
    val key: String,
    val productId: String,
    val color: String,
    val size: String,
    val quantity: Int,
    val unitPrice: Int,
    val title: String,
    val image: String,
    val oldPrice: Int
)
