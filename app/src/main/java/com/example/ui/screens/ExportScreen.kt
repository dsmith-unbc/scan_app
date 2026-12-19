package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ReceiptType
import com.example.data.Vehicle
import com.example.data.formatCurrency
import com.example.export.ExcelExporter
import com.example.ui.LedgerUiState
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPine
import com.example.ui.theme.EmeraldPineDeep
import com.example.ui.theme.monoAmountStyle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class ExportScope(val label: String) {
    ALL("All Receipts"),
    GAS("Gas Only"),
    GROCERY("Grocery Only"),
    TRANSIT("Transit Only"),
    PRESCRIPTION("Prescriptions Only"),
    WARRANTY("Warranties Only"),
    MISC("Misc Only")
}

private enum class ExportRange(val label: String) {
    ALL_TIME("All Time"),
    THIS_MONTH("This Month"),
    LAST_30("Last 30 Days"),
    THIS_YEAR("This Year")
}

@Composable
fun ExportScreen(
    uiState: LedgerUiState,
    vehicles: List<Vehicle> = emptyList(),
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedScope by remember { mutableStateOf(ExportScope.ALL) }
    var selectedRange by remember { mutableStateOf(ExportRange.ALL_TIME) }
    var isExporting by remember { mutableStateOf(false) }

    val allReceipts = (uiState as? LedgerUiState.Success)?.receipts.orEmpty()

    val filteredReceipts = remember(allReceipts, selectedScope, selectedRange) {
        val cutoffDate = computeCutoffDate(selectedRange)
        allReceipts.filter { r ->
            val scopeOk = when (selectedScope) {
                ExportScope.ALL -> true
                ExportScope.GAS -> r.parsedType == ReceiptType.GAS
                ExportScope.GROCERY -> r.parsedType == ReceiptType.GROCERY
                ExportScope.TRANSIT -> r.parsedType == ReceiptType.TRANSIT
                ExportScope.PRESCRIPTION -> r.parsedType == ReceiptType.PRESCRIPTION
                ExportScope.WARRANTY -> r.parsedType == ReceiptType.WARRANTY
                ExportScope.MISC -> r.parsedType == ReceiptType.MISC
            }
            val rangeOk = cutoffDate == null || r.purchaseDate >= cutoffDate
            scopeOk && rangeOk
        }
    }

    val gasCount = remember(filteredReceipts) { filteredReceipts.count { it.parsedType == ReceiptType.GAS } }
    val rxCount = remember(filteredReceipts) { filteredReceipts.count { it.parsedType == ReceiptType.PRESCRIPTION } }
    val warrantyCount = remember(filteredReceipts) { filteredReceipts.count { it.parsedType == ReceiptType.WARRANTY } }
    val miscCount = remember(filteredReceipts) { filteredReceipts.count { it.parsedType == ReceiptType.MISC } }
    val lineItemCount = remember(filteredReceipts) {
        filteredReceipts
            .filter { it.parsedType == ReceiptType.GROCERY }
            .sumOf { it.lineItems.size }
    }
    val totalAmount = remember(filteredReceipts) { filteredReceipts.sumOf { it.total } }

    // Zero-permission Storage Access Framework CreateDocument launcher for .xlsx
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExcelExporter.XLSX_MIME_TYPE)
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val result = ExcelExporter.writeToUri(
                    context = context,
                    uri = uri,
                    receipts = filteredReceipts,
                    vehicles = vehicles
                )
                isExporting = false
                result.onSuccess {
                    onMessage("Excel workbook saved (${filteredReceipts.size} receipts)")
                }.onFailure { err ->
                    onMessage(err.localizedMessage ?: "Failed to save Excel file")
                }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Excel Export",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Generate formatted 8-sheet .xlsx workbooks ready for Excel or Sheets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Preview Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(listOf(EmeraldPine, EmeraldPineDeep))
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.TableChart,
                                contentDescription = null,
                                tint = EmeraldBright,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = ExcelExporter.suggestedFileName(selectedScope.name),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "8-sheet Excel Workbook (.xlsx)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PreviewStat("Total", "${filteredReceipts.size}", Modifier.weight(1f))
                            PreviewStat("Gas", "$gasCount", Modifier.weight(1f))
                            PreviewStat("Rx", "$rxCount", Modifier.weight(1f))
                            PreviewStat("Warr.", "$warrantyCount", Modifier.weight(1f))
                            PreviewStat("Misc", "$miscCount", Modifier.weight(1f))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text(
                                text = "Total Exported Value",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = formatCurrency(totalAmount),
                                style = monoAmountStyle(22f, FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Filters Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Receipt Category", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExportScope.entries.forEach { option ->
                                    FilterChip(
                                        selected = selectedScope == option,
                                        onClick = { selectedScope = option },
                                        label = { Text(option.label) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("export_scope_${option.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Date Range", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExportRange.entries.forEach { range ->
                                    FilterChip(
                                        selected = selectedRange == range,
                                        onClick = { selectedRange = range },
                                        label = { Text(range.label) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("export_range_${range.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sheet Structure Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Included Worksheet Tabs", style = MaterialTheme.typography.titleSmall)
                        SheetBullet(
                            "Sheet 1: All Receipts",
                            "Date, season, car, buyer, card last 4, fuel units, odometer, location, totals & SUM formulas"
                        )
                        SheetBullet(
                            "Sheet 2: Gas Log",
                            "Station, car, grade, volume, price/unit, normalized $/L & $/gal, odometer, location & AVERAGEIF"
                        )
                        SheetBullet(
                            "Sheet 3: Grocery Items",
                            "Season, store, itemized products, categories, qty, prices, buyer, card last 4 & location"
                        )
                        SheetBullet(
                            "Sheet 4: Garage Summary",
                            "Per-vehicle fill-ups, total gas cost, km & mi driven, L & gal, avg price, L/100km & MPG"
                        )
                        SheetBullet(
                            "Sheet 5: Transit Log",
                            "TransLink, bus, taxi & BC Ferries trips with provider, buyer, card last 4, location, route notes & totals"
                        )
                        SheetBullet(
                            "Sheet 6: Prescriptions (Tax)",
                            "Tax year, Pharmacy / Eye Care category, clinic, patient/buyer, card last 4, subtotal, tax & total paid"
                        )
                        SheetBullet(
                            "Sheet 7: Miscellaneous",
                            "Custom category, merchant/payee, year, buyer, card last 4, location, notes & totals"
                        )
                        SheetBullet(
                            "Sheet 8: Warranties",
                            "Purchase date, store, product, serial/model #, term, expiry date, coverage status, photos & totals"
                        )
                    }
                }
            }

            // Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            createDocumentLauncher.launch(
                                ExcelExporter.suggestedFileName(selectedScope.name)
                            )
                        },
                        enabled = !isExporting && filteredReceipts.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_save_xlsx_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Excel (.xlsx) to Device", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val result = ExcelExporter.exportToShareUri(
                                    context = context,
                                    receipts = filteredReceipts,
                                    vehicles = vehicles,
                                    scopeLabel = selectedScope.name
                                )
                                isExporting = false
                                result.onSuccess { uri ->
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = ExcelExporter.XLSX_MIME_TYPE
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        putExtra(Intent.EXTRA_SUBJECT, "SnapLedger Receipt Export")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Share Excel Workbook")
                                    )
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "Failed to create Excel file")
                                }
                            }
                        },
                        enabled = !isExporting && filteredReceipts.isNotEmpty(),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("export_share_xlsx_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Workbook (.xlsx)", style = MaterialTheme.typography.labelLarge)
                    }

                    if (filteredReceipts.isEmpty()) {
                        Text(
                            text = "No receipts match this filter yet. Add or scan a receipt to export.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1
            )
            Text(
                text = value,
                style = monoAmountStyle(16f, FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SheetBullet(title: String, desc: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Column {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun computeCutoffDate(range: ExportRange): String? {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val cal = Calendar.getInstance()
    return when (range) {
        ExportRange.ALL_TIME -> null
        ExportRange.THIS_MONTH -> {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            fmt.format(cal.time)
        }
        ExportRange.LAST_30 -> {
            cal.add(Calendar.DAY_OF_YEAR, -30)
            fmt.format(cal.time)
        }
        ExportRange.THIS_YEAR -> {
            cal.set(Calendar.MONTH, Calendar.JANUARY)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            fmt.format(cal.time)
        }
    }
}
