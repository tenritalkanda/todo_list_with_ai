package com.tenri.daftarbelanja.nlu

import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.ShoppingListRepository
import com.tenri.daftarbelanja.data.normalizeItemName
import com.tenri.daftarbelanja.ui.formatItemQuantity

data class ItemSpec(
    val name: String,
    val quantity: Double? = null,
    val unit: String? = null,
)

sealed interface ShoppingAction {
    data class Add(val items: List<ItemSpec>) : ShoppingAction

    data class Update(
        val targetName: String? = null,
        val newName: String? = null,
        val quantity: Double? = null,
        val unit: String? = null,
        val isBought: Boolean? = null,
    ) : ShoppingAction

    data class Delete(
        val targetName: String? = null,
        val allMatches: Boolean = false,
    ) : ShoppingAction

    data class Search(val targetName: String? = null) : ShoppingAction

    data object Read : ShoppingAction
}

internal fun String.sentenceCase(): String =
    replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

// Matching sengaja longgar dua arah: "susu" cocok dengan "susu uht",
// dan "susu uht" juga cocok dengan "susu".
internal fun normalizedNameMatches(normalizedName: String, normalizedTarget: String): Boolean =
    normalizedName.contains(normalizedTarget) || normalizedTarget.contains(normalizedName)

sealed interface CommandResult {
    val message: String

    data class Success(override val message: String, val lastAffectedName: String? = null) : CommandResult
    data class Clarification(override val message: String) : CommandResult
    data class Failure(override val message: String) : CommandResult
}

/**
 * Menjalankan aksi hasil parsing AI. `lastAffectedName` = barang terakhir yang
 * dibahas, supaya perintah lanjutan tanpa nama ("jumlahnya jadi 2") tahu targetnya.
 */
class ShoppingCommandExecutor(
    private val repository: ShoppingListRepository,
) {
    suspend fun execute(
        actions: List<ShoppingAction>,
        lastAffectedName: String?,
    ): CommandResult {
        if (actions.isEmpty()) return CommandResult.Clarification("Perintah belum bisa dipahami. Coba ulangi dengan lebih jelas.")

        val messages = mutableListOf<String>()
        var lastAffected = lastAffectedName

        for (action in actions) {
            when (action) {
                is ShoppingAction.Add -> {
                    val result = addItems(action.items)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                    result.lastAffectedName?.let { lastAffected = it }
                }

                ShoppingAction.Read -> {
                    messages += readList()
                }

                is ShoppingAction.Update -> {
                    val result = updateItem(action, lastAffected)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                    result.lastAffectedName?.let { lastAffected = it }
                }

                is ShoppingAction.Delete -> {
                    val result = deleteItem(action, lastAffected)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                    lastAffected = null
                }

                is ShoppingAction.Search -> {
                    val result = searchItems(action.targetName)
                    if (result !is CommandResult.Success) return result
                    messages += result.message
                }
            }
        }

        return CommandResult.Success(
            message = messages.joinToString(" "),
            lastAffectedName = lastAffected,
        )
    }

    private suspend fun addItems(specs: List<ItemSpec>): CommandResult {
        if (specs.isEmpty()) return CommandResult.Clarification("Nama barang belum terdengar jelas.")
        val existing = repository.getItems()
        val pendingNames = existing
            .filterNot { it.isBought }
            .map { it.normalizedName }
            .toMutableSet()
        var lastAddedName: String? = null
        var lastAffected: String? = null
        var addedCount = 0
        val messages = mutableListOf<String>()

        for (spec in specs) {
            val normalized = normalizeItemName(spec.name)
            if (normalized in pendingNames) {
                return CommandResult.Clarification("${spec.name} sudah ada di daftar. Mau mengubah jumlahnya?")
            }
            val bought = existing.firstOrNull { it.isBought && it.normalizedName == normalized }
            if (bought != null) {
                val revived = bought.copy(
                    name = spec.name,
                    quantity = spec.quantity ?: bought.quantity,
                    unit = spec.unit ?: bought.unit,
                    isBought = false,
                )
                if (!repository.updateItem(revived)) {
                    return CommandResult.Failure("${spec.name} gagal dikembalikan ke daftar.")
                }
                messages += "${spec.name.sentenceCase()} dikembalikan ke belum dibeli."
            } else {
                val created = repository.addItem(spec.name, spec.quantity, spec.unit)
                lastAddedName = created.name
                addedCount++
            }
            pendingNames += normalized
            lastAffected = spec.name
        }

        when {
            addedCount == 1 -> messages.add(0, "${lastAddedName?.sentenceCase()} ditambahkan.")
            addedCount > 1 -> messages.add(0, "$addedCount barang ditambahkan.")
        }
        return CommandResult.Success(
            message = messages.joinToString(" "),
            lastAffectedName = lastAffected,
        )
    }

    private suspend fun updateItem(
        action: ShoppingAction.Update,
        lastAffectedName: String?,
    ): CommandResult {
        if (action.newName == null && action.quantity == null && action.unit == null && action.isBought == null) {
            return CommandResult.Clarification("Perubahan apa yang mau dilakukan?")
        }
        val item = resolveItem(action.targetName, lastAffectedName, preferBought = action.isBought == false)
            ?: return targetNotFoundOrUnclear(action.targetName, lastAffectedName, "diubah")

        val updated = item.copy(
            name = action.newName?.trim().takeUnless { it.isNullOrEmpty() } ?: item.name,
            quantity = action.quantity ?: item.quantity,
            unit = action.unit ?: item.unit,
            isBought = action.isBought ?: item.isBought,
        )
        return runCatching { repository.updateItem(updated) }.fold(
            onSuccess = { updatedSuccessfully ->
                if (updatedSuccessfully) {
                    val message = when (action.isBought) {
                        false -> "${item.name.sentenceCase()} dikembalikan ke belum dibeli."
                        true -> "${item.name.sentenceCase()} ditandai sudah dibeli."
                        null -> "${item.name.sentenceCase()} diubah."
                    }
                    CommandResult.Success(message, updated.name)
                } else {
                    CommandResult.Failure("${item.name} tidak ditemukan di daftar.")
                }
            },
            onFailure = {
                CommandResult.Failure("Perubahan tidak valid. Cek nama, jumlah, dan satuannya.")
            },
        )
    }

    private suspend fun deleteItem(
        action: ShoppingAction.Delete,
        lastAffectedName: String?,
    ): CommandResult {
        val targetName = action.targetName?.takeIf { it.isNotBlank() } ?: lastAffectedName
        if (action.allMatches) {
            val matches = targetName?.let { findMatchingItems(it) }.orEmpty()
            if (matches.isEmpty()) {
                return CommandResult.Clarification(
                    targetName?.let { "$it tidak ditemukan di daftar belanja." } ?: "Barang mana yang mau dihapus?",
                )
            }
            val deleted = matches.count { repository.deleteItem(it.id) }
            if (deleted == 0) return CommandResult.Failure("${matches.first().name} gagal dihapus.")
            val names = matches.map { it.name.sentenceCase() }.distinct()
            val message = if (deleted == 1) {
                "${matches.first().name.sentenceCase()} dihapus."
            } else {
                "$deleted barang dihapus: ${names.joinToString(", ")}."
            }
            return CommandResult.Success(message, null)
        }

        val item = resolveItem(action.targetName, lastAffectedName)
            ?: return targetNotFoundOrUnclear(action.targetName, lastAffectedName, "dihapus")

        return if (repository.deleteItem(item.id)) {
            CommandResult.Success("${item.name.sentenceCase()} dihapus.", null)
        } else {
            CommandResult.Failure("${item.name} tidak ditemukan di daftar.")
        }
    }

    private suspend fun searchItems(targetName: String?): CommandResult {
        if (targetName.isNullOrBlank()) {
            return CommandResult.Clarification("Barang apa yang mau dicari?")
        }
        val matches = findMatchingItems(targetName)
        if (matches.isEmpty()) {
            return CommandResult.Success("$targetName tidak ada di daftar belanja.", null)
        }
        val details = matches.joinToString("; ") { item ->
            val quantityText = formatItemQuantity(item.quantity, item.unit)
            val status = if (item.isBought) "sudah dibeli" else "belum dibeli"
            listOfNotNull(item.name.sentenceCase(), quantityText, status).joinToString(" ")
        }
        val message = if (matches.size == 1) {
            "$details."
        } else {
            "Ada ${matches.size} barang cocok: $details."
        }
        return CommandResult.Success(message, null)
    }

    private suspend fun findMatchingItems(targetName: String): List<ShoppingItemEntity> {
        val normalizedTarget = normalizeItemName(targetName)
        val allItems = repository.getItems()
        val exact = allItems.filter { it.normalizedName == normalizedTarget }
        val matches = exact.ifEmpty {
            allItems.filter { normalizedNameMatches(it.normalizedName, normalizedTarget) }
        }
        return matches.sortedBy { it.isBought }
    }

    private suspend fun readList(): String {
        val items = repository.getItems().filterNot { it.isBought }
        if (items.isEmpty()) return "Daftar belanja masih kosong."
        val content = items.joinToString(", ") { item ->
            listOfNotNull(item.name.sentenceCase(), formatItemQuantity(item.quantity, item.unit)).joinToString(" ")
        }
        return "Daftar belanja: $content."
    }

    // Barang belum dibeli didahulukan saat resolve — aksi seperti hapus atau
    // ubah jumlah hampir selalu ditujukan ke belanjaan yang belum dibeli.
    private suspend fun resolveItem(
        targetName: String?,
        lastAffectedName: String?,
        preferBought: Boolean = false,
    ): ShoppingItemEntity? {
        val effectiveTarget = targetName?.takeIf { it.isNotBlank() } ?: lastAffectedName ?: return null
        val normalizedTarget = normalizeItemName(effectiveTarget)
        val allItems = repository.getItems()
        val pools = if (preferBought) {
            listOf(allItems.filter { it.isBought }, allItems.filterNot { it.isBought })
        } else {
            listOf(allItems.filterNot { it.isBought }, allItems.filter { it.isBought })
        }
        for (pool in pools) {
            val exact = pool.filter { it.normalizedName == normalizedTarget }
            if (exact.size == 1) return exact.single()
            if (exact.size > 1) return null
            val partial = pool.filter { normalizedNameMatches(it.normalizedName, normalizedTarget) }
            if (partial.size == 1) return partial.single()
            if (partial.size > 1) return null
        }
        return null
    }

    private suspend fun targetNotFoundOrUnclear(
        targetName: String?,
        lastAffectedName: String?,
        operation: String,
    ): CommandResult.Clarification {
        val effectiveTarget = targetName?.takeIf { it.isNotBlank() } ?: lastAffectedName
        if (effectiveTarget == null) {
            return CommandResult.Clarification("Barang mana yang mau $operation?")
        }
        val normalizedTarget = normalizeItemName(effectiveTarget)
        val matches = repository.getItems()
            .filter { normalizedNameMatches(it.normalizedName, normalizedTarget) }
            .sortedBy { it.isBought }
        return if (matches.size > 1) {
            CommandResult.Clarification("Ada beberapa barang mirip: ${matches.joinToString(", ") { it.name }}. Yang mana yang dimaksud?")
        } else {
            CommandResult.Clarification("$effectiveTarget tidak ditemukan di daftar belanja.")
        }
    }
}
