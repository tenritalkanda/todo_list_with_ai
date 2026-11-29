package com.tenri.daftarbelanja.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tenri.daftarbelanja.data.ShoppingItemEntity
import kotlin.math.roundToInt

@Composable
internal fun ProgressCard(bought: Int, total: Int) {
    val progress by animateFloatAsState(
        targetValue = if (total == 0) 0f else bought.toFloat() / total,
        animationSpec = tween(durationMillis = 500),
        label = "shopping-progress",
    )
    val percent = if (total == 0) 0 else ((bought * 100f) / total).roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bought == total) "Semua sudah dibeli" else "Sudah dibeli",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$bought dari $total item",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f))
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
internal fun EmptyShoppingList(
    suggestionsEnabled: Boolean,
    onSuggestionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconHeaderCircle(imageVector = AppIcons.Basket)
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Daftar masih kosong",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (suggestionsEnabled) {
                "Ketuk mikrofon dan sebutkan barang yang perlu dibeli."
            } else {
                "Atur API key di atas untuk mulai menggunakan perintah suara."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (suggestionsEnabled) {
            Spacer(Modifier.height(24.dp))
            ExampleCommandChip(
                text = "Tambah jeruk 2 kg",
                onClick = { onSuggestionSelected("Tambah jeruk 2 kg") },
            )
            Spacer(Modifier.height(8.dp))
            ExampleCommandChip(
                text = "Hapus susu dari daftar",
                onClick = { onSuggestionSelected("Hapus susu dari daftar") },
            )
        }
    }
}

/**
 * Daftar belanja lengkap: kartu progres di atas, lalu item dikelompokkan
 * per status "Belum dibeli" / "Sudah dibeli". Item digeser untuk hapus,
 * diketuk untuk tandai beli, ditahan untuk edit.
 */
@Composable
internal fun ShoppingItems(
    pendingItems: List<ShoppingItemEntity>,
    boughtItems: List<ShoppingItemEntity>,
    onBoughtChanged: (ShoppingItemEntity, Boolean) -> Unit,
    onDeleteItem: (ShoppingItemEntity) -> Unit,
    onEditItem: (ShoppingItemEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "progress") {
            ProgressCard(bought = boughtItems.size, total = pendingItems.size + boughtItems.size)
        }
        if (pendingItems.isNotEmpty()) {
            item(key = "pending-header") {
                SectionHeader(title = "Belum dibeli", count = pendingItems.size)
            }
            items(items = pendingItems, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    onBoughtChanged = { isBought -> onBoughtChanged(item, isBought) },
                    onDelete = { onDeleteItem(item) },
                    onEdit = { onEditItem(item) },
                )
            }
        }
        if (boughtItems.isNotEmpty()) {
            item(key = "bought-header") {
                SectionHeader(title = "Sudah dibeli", count = boughtItems.size)
            }
            items(items = boughtItems, key = { it.id }) { item ->
                ShoppingItemRow(
                    item = item,
                    onBoughtChanged = { isBought -> onBoughtChanged(item, isBought) },
                    onDelete = { onDeleteItem(item) },
                    onEdit = { onEditItem(item) },
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItemEntity,
    onBoughtChanged: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
) {
    val quantityText = formatItemQuantity(item.quantity, item.unit)
    val checked = item.isBought
    val dismissState = rememberSwipeToDismissBoxState()

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                },
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        },
        onDismiss = { onDelete() },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (checked) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .combinedClickable(
                        role = Role.Checkbox,
                        onClick = { onBoughtChanged(!checked) },
                        onLongClick = onEdit,
                    )
                    .semantics {
                        toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
                        customActions = listOf(
                            CustomAccessibilityAction("Edit ${item.name}") {
                                onEdit()
                                true
                            },
                            CustomAccessibilityAction("Hapus ${item.name}") {
                                onDelete()
                                true
                            },
                        )
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckIndicator(checked = checked)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = item.name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (checked) FontWeight.Normal else FontWeight.SemiBold,
                    color = if (checked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (checked) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (quantityText != null) {
                    Spacer(Modifier.width(12.dp))
                    QuantityPill(text = quantityText, muted = checked)
                }
            }
        }
    }
}

@Composable
private fun CheckIndicator(checked: Boolean) {
    val fillAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "check-fill",
    )
    val pop by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 520f),
        label = "check-pop",
    )
    val borderColor = if (checked) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = fillAlpha))
            .border(BorderStroke(1.5.dp, borderColor), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary.copy(alpha = fillAlpha),
            modifier = Modifier.size(16.dp).scale(pop),
        )
    }
}

@Composable
private fun QuantityPill(text: String, muted: Boolean) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (muted) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
