package com.tik_market.pos

import com.tik_market.api.ApiClient
import com.tik_market.api.syncPosEvent
import com.tik_market.api.fetchPosEvents
import com.tik_market.api.dto.ApiProduct
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.datetime.Clock

@Serializable
data class PosProduct(
    val id: Int,
    val title: String,
    val price: Int,
    val stock: Int,
    val unit: String = "pièce"
)

@Serializable
data class PosEvent(
    @SerialName("event_id") val eventId: String,
    @SerialName("event_type") val eventType: String,
    @SerialName("shop_id") val shopId: Int,
    @SerialName("product_id") val productId: Int? = null,
    @SerialName("product_name") val productName: String,
    val quantity: Int,
    @SerialName("unit_price") val unitPrice: Int = 0,
    @SerialName("customer_name") val customerName: String = "",
    @SerialName("payment_method") val paymentMethod: String = "cash",
    @SerialName("stock_direction") val stockDirection: String = "in",
    @SerialName("occurred_at") val occurredAt: Long = Clock.System.now().toEpochMilliseconds(),
    @SerialName("receipt_number") val receiptNumber: String = "",
    val synced: Boolean = false,
    @SerialName("stock_conflict") val stockConflict: Boolean = false
) {
    val total: Int get() = if (eventType == "sale") quantity * unitPrice else 0
    val cashAmount: Int get() = if (eventType == "sale" || eventType == "expense" || eventType.startsWith("cash_")) quantity * unitPrice else 0
}

@Serializable
data class PosSyncResponse(
    val ok: Boolean = false,
    @SerialName("event_id") val eventId: String = "",
    @SerialName("stock_conflict") val stockConflict: Boolean = false,
    val message: String = ""
)

@Serializable
data class PosEventsResponse(val events: List<PosEvent> = emptyList())

object PosStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private fun productsKey(shopId: Int) = "shop_${shopId}_catalog"
    private fun eventsKey(shopId: Int) = "shop_${shopId}_events"

    fun loadProducts(shopId: Int): List<PosProduct> = runCatching {
        json.decodeFromString<List<PosProduct>>(OfflinePosStorage.read(productsKey(shopId)) ?: "[]")
    }.getOrDefault(emptyList())

    fun saveProducts(shopId: Int, products: List<PosProduct>) {
        OfflinePosStorage.write(productsKey(shopId), json.encodeToString(products))
    }

    fun loadEvents(shopId: Int): List<PosEvent> = runCatching {
        json.decodeFromString<List<PosEvent>>(OfflinePosStorage.read(eventsKey(shopId)) ?: "[]")
    }.getOrDefault(emptyList())

    fun saveEvents(shopId: Int, events: List<PosEvent>) {
        OfflinePosStorage.write(eventsKey(shopId), json.encodeToString(events.takeLast(500)))
    }

    fun replaceCatalog(shopId: Int, products: List<ApiProduct>) = saveProducts(shopId, products.map {
        PosProduct(it.id, it.title, it.price, it.stock, it.unit)
    })

    suspend fun sync(event: PosEvent): PosSyncResponse {
        val body = json.encodeToString(event.copy(synced = false))
        return json.decodeFromString(ApiClient.syncPosEvent(body))
    }

    suspend fun fetchEvents(shopId: Int): List<PosEvent> {
        val response = json.decodeFromString<PosEventsResponse>(ApiClient.fetchPosEvents(shopId))
        return response.events
    }

    fun mergeEvents(local: List<PosEvent>, remote: List<PosEvent>): List<PosEvent> =
        (remote + local).associateBy { it.eventId }.values.sortedBy { it.occurredAt }.takeLast(500)
}
