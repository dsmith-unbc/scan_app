package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ReceiptType
import com.example.data.formatCurrency
import com.example.data.formatDisplayDate
import com.example.data.formatDistance
import com.example.data.formatFuelVolume
import com.example.ui.BatchItemStatus
import com.example.ui.BatchReceiptItem
import com.example.ui.components.FullScreenReceiptPhotoDialog
import com.example.ui.components.rememberImageBitmap
import com.example.ui.theme.EyeCareIndigo
import com.example.ui.theme.EyeCareIndigoSoft
import com.example.ui.theme.FuelAmber
import com.example.ui.theme.FuelAmberSoft
import com.example.ui.theme.GrocerySage
import com.example.ui.theme.GrocerySageSoft
import com.example.ui.theme.MiscSlate
import com.example.ui.theme.MiscSlateSoft
import com.example.ui.theme.RxViolet
import com.example.ui.theme.RxVioletSoft
import com.example.ui.theme.TransitBlue
import com.example.ui.theme.TransitBlueSoft
import com.example.ui.theme.WarrantyTeal
import com.example.ui.theme.WarrantyTealSoft
import com.example.ui.theme.monoAmountStyle

@Composable
fun BatchImportScreen(
    items: List<BatchReceiptItem>,
    isSavingAll: Boolean,
    onAddMorePhotos: (List<android.net.Uri>) -> Unit,
    onReviewItem: (BatchReceiptItem) -> Unit,
    onManualFallback: (BatchReceiptItem) -> Unit,
    onRetryItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onSaveAllReady: () -> Unit,
    onClose: () -> Unit
) {
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var viewingPhotoItem by remember { mutableStateOf<BatchReceiptItem?>(null) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddMorePhotos(uris)
        }
    }

    val savedCount = items.count { it.status == BatchItemStatus.SAVED }
    val readyCount = items.count { it.status == BatchItemStatus.READY }
    val validReadyCount = items.count {
        it.status == BatchItemStatus.READY &&
            it.receipt != null &&
            it.receipt.merchantName.isNotBlank() &&
            it.receipt.total > 0.0
    }
    val processingCount = items.count {
        it.status == BatchItemStatus.ANALYZING || it.status == BatchItemStatus.QUEUED
    }
    val failedCount = items.count { it.status == BatchItemStatus.FAILED }
    val doneProcessing = items.size - processingCount
    val hasUnsaved = readyCount > 0 || processingCount > 0 || failedCount > 0

    fun requestClose() {
        if (isSavingAll) return
        if (hasUnsaved) {
            showDiscardConfirm = true
        } else {
            onClose()
        }
    }

    BackHandler(enabled = !isSavingAll, onBack = { requestClose() })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = { requestClose() },
                        modifier = Modifier.testTag("batch_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Batch Import (${items.size})",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = when {
                            processingCount > 0 -> "Analyzing ${doneProcessing + 1} of ${items.size}…"
                            items.isEmpty() -> "Pick multiple receipt photos to process"
                            else -> buildList {
                                if (readyCount > 0) add("$readyCount ready")
                                if (savedCount > 0) add("$savedCount saved")
                                if (failedCount > 0) add("$failedCount failed")
                            }.joinToString(" • ").ifBlank { "All done" }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            multiPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isSavingAll,
                        modifier = Modifier.testTag("batch_add_more_button")
                    ) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Add more receipt photos"
                        )
                    }
                }
            }

            // Progress banner while processing
            if (processingCount > 0 && items.isNotEmpty()) {
                val progress = doneProcessing.toFloat() / items.size.toFloat()
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Scanning receipts with AI OCR…",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "$doneProcessing / ${items.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            // Scrollable batch list
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No receipts in batch queue",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = {
                                multiPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Select Multiple Photos")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("batch_receipts_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.localId }) { item ->
                        BatchReceiptCard(
                            item = item,
                            onTapCard = {
                                when (item.status) {
                                    BatchItemStatus.READY, BatchItemStatus.SAVED -> onReviewItem(item)
                                    BatchItemStatus.FAILED -> onManualFallback(item)
                                    else -> Unit
                                }
                            },
                            onTapThumbnail = {
                                if (item.imageBytes != null) {
                                    viewingPhotoItem = item
                                }
                            },
                            onRetry = { onRetryItem(item.localId) },
                            onManual = { onManualFallback(item) },
                            onRemove = { onRemoveItem(item.localId) }
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }

            // Sticky bottom bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { requestClose() },
                        enabled = !isSavingAll,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("batch_done_button")
                    ) {
                        Text(if (hasUnsaved) "Close" else "Done")
                    }
                    Button(
                        onClick = onSaveAllReady,
                        enabled = !isSavingAll && validReadyCount > 0,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("batch_save_all_button")
                    ) {
                        if (isSavingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            val label = when {
                                validReadyCount > 0 -> "Save All Ready ($validReadyCount)"
                                processingCount > 0 -> "Processing…"
                                savedCount > 0 -> "All Saved"
                                else -> "Nothing Ready to Save"
                            }
                            Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    val previewItem = viewingPhotoItem
    if (previewItem != null && previewItem.imageBytes != null) {
        FullScreenReceiptPhotoDialog(
            photos = listOf(previewItem.imageBytes),
            title = previewItem.receipt?.merchantName ?: "Receipt Copy",
            onDismiss = { viewingPhotoItem = null }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Leave Batch Import?") },
            text = {
                Text(
                    buildString {
                        if (processingCount > 0) append("$processingCount photo(s) are still processing. ")
                        if (readyCount > 0) append("$readyCount ready receipt(s) haven't been saved yet. ")
                        if (failedCount > 0) append("$failedCount failed receipt(s) remain. ")
                        append("Leaving now will discard unsaved batch entries.")
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("batch_confirm_leave_button")
                ) { Text("Leave") }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) { Text("Stay") }
            }
        )
    }
}

@Composable
private fun BatchReceiptCard(
    item: BatchReceiptItem,
    onTapCard: () -> Unit,
    onTapThumbnail: () -> Unit,
    onRetry: () -> Unit,
    onManual: () -> Unit,
    onRemove: () -> Unit
) {
    val receipt = item.receipt
    val receiptType = receipt?.parsedType
    val isGas = receiptType == ReceiptType.GAS
    val thumbBitmap = rememberImageBitmap(item.imageBytes)
    val needsTotalFix = item.status == BatchItemStatus.READY &&
        receipt != null &&
        (receipt.merchantName.isBlank() || receipt.total <= 0.0)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = item.status == BatchItemStatus.READY ||
                    item.status == BatchItemStatus.SAVED ||
                    item.status == BatchItemStatus.FAILED,
                onClick = onTapCard
            )
            .testTag("batch_item_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Receipt thumbnail
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 82.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = item.imageBytes != null, onClick = onTapThumbnail),
                contentAlignment = Alignment.Center
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = "Receipt thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AsyncImage(
                        model = item.uri,
                        contentDescription = "Receipt thumbnail",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (item.status == BatchItemStatus.ANALYZING) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                    }
                }
            }

            // Details
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    when (item.status) {
                        BatchItemStatus.QUEUED -> StatusChip("Queued", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                        BatchItemStatus.ANALYZING -> StatusChip("Analyzing…", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        BatchItemStatus.READY -> {
                            if (needsTotalFix) {
                                StatusChip("Needs review", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                            } else {
                                val (chipLabel, chipBg, chipFg) = when (receiptType) {
                                    ReceiptType.GAS -> Triple("Gas • Ready", FuelAmberSoft, FuelAmber)
                                    ReceiptType.TRANSIT -> Triple("Transit • Ready", TransitBlueSoft, TransitBlue)
                                    ReceiptType.PRESCRIPTION -> if (receipt.isEyeCare) {
                                        Triple("Eye Care • Ready", EyeCareIndigoSoft, EyeCareIndigo)
                                    } else {
                                        Triple("Rx • Ready", RxVioletSoft, RxViolet)
                                    }
                                    ReceiptType.WARRANTY -> Triple("Warranty • Ready", WarrantyTealSoft, WarrantyTeal)
                                    ReceiptType.MISC -> Triple(
                                        "${receipt.customCategory.ifBlank { "Misc" }} • Ready",
                                        MiscSlateSoft,
                                        MiscSlate
                                    )
                                    else -> Triple("Grocery • Ready", GrocerySageSoft, GrocerySage)
                                }
                                StatusChip(chipLabel, chipBg, chipFg)
                            }
                        }
                        BatchItemStatus.FAILED -> StatusChip("Failed", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                        BatchItemStatus.SAVED -> StatusChip("Saved", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    if (item.status == BatchItemStatus.SAVED) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Saved",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                when (item.status) {
                    BatchItemStatus.QUEUED -> {
                        Text(
                            text = "Waiting in queue…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BatchItemStatus.ANALYZING -> {
                        Text(
                            text = "Extracting merchant, date, items & totals…",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    BatchItemStatus.FAILED -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = item.errorMessage ?: "Could not extract receipt.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = onRetry, modifier = Modifier.testTag("batch_retry_button")) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                            TextButton(onClick = onManual) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Manual")
                            }
                        }
                    }
                    BatchItemStatus.READY, BatchItemStatus.SAVED -> {
                        if (receipt != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        when (receipt.parsedType) {
                                            ReceiptType.GAS -> Icons.Rounded.LocalGasStation
                                            ReceiptType.TRANSIT -> Icons.Rounded.DirectionsTransit
                                            ReceiptType.PRESCRIPTION -> if (receipt.isEyeCare) Icons.Rounded.Visibility else Icons.Rounded.Medication
                                            ReceiptType.WARRANTY -> Icons.Rounded.Shield
                                            ReceiptType.MISC -> Icons.Rounded.Category
                                            ReceiptType.GROCERY -> Icons.Rounded.ShoppingBasket
                                        },
                                        contentDescription = null,
                                        tint = when (receipt.parsedType) {
                                            ReceiptType.GAS -> FuelAmber
                                            ReceiptType.TRANSIT -> TransitBlue
                                            ReceiptType.PRESCRIPTION -> if (receipt.isEyeCare) EyeCareIndigo else RxViolet
                                            ReceiptType.WARRANTY -> WarrantyTeal
                                            ReceiptType.MISC -> MiscSlate
                                            ReceiptType.GROCERY -> GrocerySage
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = receipt.merchantName.ifBlank { "Unnamed Merchant" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatCurrency(receipt.total),
                                    style = monoAmountStyle(14.5f, FontWeight.Bold)
                                )
                            }
                            val meta = buildList {
                                add(formatDisplayDate(receipt.purchaseDate))
                                if (isGas) {
                                    if (receipt.effectiveFuelVolume > 0.0) add(formatFuelVolume(receipt.effectiveFuelVolume, receipt.parsedFuelUnit))
                                    if (receipt.odometer > 0.0) add("${formatDistance(receipt.odometer, receipt.parsedDistanceUnit)} odo")
                                    if (receipt.distanceTraveled > 0.0) add("${formatDistance(receipt.distanceTraveled, receipt.parsedDistanceUnit)} trip")
                                } else {
                                    if (receipt.parsedType == ReceiptType.WARRANTY && receipt.warrantyProduct.isNotBlank()) add(receipt.warrantyProduct)
                                    if (receipt.parsedType == ReceiptType.MISC && receipt.customCategory.isNotBlank()) add(receipt.customCategory)
                                    if (receipt.lineItems.isNotEmpty()) add("${receipt.lineItems.size} items")
                                    if (receipt.buyerInitials.isNotBlank()) add(receipt.buyerInitials)
                                    if (receipt.cardLast4.isNotBlank()) add("••${receipt.cardLast4}")
                                }
                            }.joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (item.status == BatchItemStatus.SAVED) "Tap to view or edit" else "Tap to review & edit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Remove button for unsaved items
            if (item.status != BatchItemStatus.SAVED) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("batch_remove_item_button")
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Remove from batch",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    label: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color
) {
    Surface(shape = RoundedCornerShape(6.dp), color = containerColor) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
