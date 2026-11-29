package com.tenri.daftarbelanja.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import com.tenri.daftarbelanja.data.collapseWhitespace
import com.tenri.daftarbelanja.data.normalizeItemName

internal sealed interface ItemEditorTarget {
    data object Add : ItemEditorTarget
    data class Edit(val item: ShoppingItemEntity) : ItemEditorTarget
}

/**
 * Dialog tambah/edit barang manual. Kalau nama yang diketik ternyata sudah
 * ada di daftar, user tidak ditolak mentah — ditawari shortcut untuk edit
 * barang yang sudah ada itu.
 */
@Composable
internal fun ItemEditorDialog(
    target: ItemEditorTarget,
    items: List<ShoppingItemEntity>,
    onSave: (String, Double?, String?) -> Unit,
    onEditExisting: (ShoppingItemEntity) -> Unit,
    onDismiss: () -> Unit,
    photoName: String? = null,
    onPhotoBytes: ((ByteArray) -> Unit)? = null,
    onPhotoRemoved: (() -> Unit)? = null,
) {
    val initialItem = (target as? ItemEditorTarget.Edit)?.item
    var name by remember(target) { mutableStateOf(initialItem?.name.orEmpty()) }
    var quantityText by remember(target) { mutableStateOf(formatQuantityInput(initialItem?.quantity)) }
    var unitText by remember(target) { mutableStateOf(initialItem?.unit.orEmpty()) }
    var error by remember(target) { mutableStateOf<String?>(null) }
    var duplicate by remember(target) { mutableStateOf<ShoppingItemEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (initialItem == null) "Tambah barang" else "Edit barang",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                        duplicate = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nama barang") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextField(
                        value = quantityText,
                        onValueChange = {
                            quantityText = it
                            error = null
                            duplicate = null
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Jumlah") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                    )
                    TextField(
                        value = unitText,
                        onValueChange = {
                            unitText = it
                            error = null
                            duplicate = null
                        },
                        modifier = Modifier.weight(1f),
                        label = { Text("Satuan") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
                if (initialItem != null && onPhotoBytes != null && onPhotoRemoved != null) {
                    PhotoPickerSection(
                        photoModel = rememberPhotoFile(photoName),
                        onPhotoBytes = onPhotoBytes,
                        onPhotoRemoved = onPhotoRemoved,
                    )
                }
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                duplicate?.let { existing ->
                    TextButton(
                        onClick = { onEditExisting(existing) },
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Text("Edit ${existing.name}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanName = collapseWhitespace(name)
                    if (cleanName.isEmpty()) {
                        error = "Nama barang tidak boleh kosong."
                        return@TextButton
                    }
                    val quantity = parseQuantityInput(quantityText)
                    if (quantityText.isNotBlank() && (quantity == null || quantity <= 0)) {
                        error = "Jumlah harus angka lebih dari nol."
                        return@TextButton
                    }
                    val normalizedName = normalizeItemName(cleanName)
                    val duplicateItem = if (initialItem?.normalizedName != normalizedName) {
                        items.firstOrNull {
                            it.id != initialItem?.id &&
                                !it.isBought &&
                                it.normalizedName == normalizedName
                        }
                    } else {
                        null
                    }
                    if (duplicateItem != null) {
                        duplicate = duplicateItem
                        error = "$cleanName sudah ada di daftar."
                        return@TextButton
                    }
                    onSave(cleanName, quantity, unitText.trim().takeIf { it.isNotEmpty() })
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
