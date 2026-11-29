package com.tenri.daftarbelanja.nlu

import kotlin.math.roundToLong
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ReceiptScanResult(
    val store: String?,
    val date: String?,
    val items: List<ReceiptScanItem>,
    val totalItems: Int?,
    val totalDiscount: Long?,
    val totalShopping: Long?,
    val cash: Long?,
    val change: Long?,
)

data class ReceiptScanItem(
    val name: String,
    val quantity: Double?,
    val unit: String?,
    val unitPrice: Long?,
    val totalPrice: Long?,
)

fun parseReceiptScanPayload(payload: String): ReceiptScanResult {
    val root = Json.parseToJsonElement(unwrapMarkdownJson(payload)).jsonObject
    val itemsElement = root["items"] ?: throw IllegalArgumentException("Hasil scan tidak berisi daftar item")
    val items = itemsElement.jsonArray.map { element ->
        val item = element.jsonObject
        val name = item.stringValue("name") ?: throw IllegalArgumentException("Hasil scan berisi item tanpa nama")
        ReceiptScanItem(
            name = name,
            quantity = item.doubleValue("quantity"),
            unit = item.stringValue("unit"),
            unitPrice = item.longValue("unit_price"),
            totalPrice = item.longValue("total_price"),
        )
    }
    if (items.isEmpty()) throw IllegalArgumentException("Hasil scan tidak berisi item")

    return ReceiptScanResult(
        store = root.stringValue("store"),
        date = root.stringValue("date"),
        items = items,
        totalItems = root.longValue("total_item")?.toInt(),
        totalDiscount = root.longValue("total_discount"),
        totalShopping = root.longValue("total_shopping"),
        cash = root.longValue("cash"),
        change = root.longValue("change"),
    )
}

private fun JsonObject.stringValue(key: String): String? =
    this[key]?.jsonPrimitiveOrNull()?.content?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

private fun JsonObject.longValue(key: String): Long? =
    this[key]?.jsonPrimitiveOrNull()?.let(::parseFlexibleLong)

private fun JsonObject.doubleValue(key: String): Double? =
    this[key]?.jsonPrimitiveOrNull()?.content?.trim()
        ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
        ?.replace(',', '.')
        ?.toDoubleOrNull()

private fun JsonElement.jsonPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

// Harga di struk Indonesia sering pakai pemisah ribuan ("15.000" atau
// "15,000") dan model kadang mengembalikannya sebagai string, bukan number.
private fun parseFlexibleLong(primitive: JsonPrimitive): Long? {
    val raw = primitive.content.trim()
    if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
    val compact = raw.replace(" ", "")
    if (Regex("^-?\\d{1,3}([.,]\\d{3})+$").matches(compact)) {
        val sign = if (compact.startsWith("-")) "-" else ""
        val digits = compact.filter(Char::isDigit)
        return (sign + digits).toLongOrNull()
    }
    return compact.toDoubleOrNull()?.roundToLong()
}
