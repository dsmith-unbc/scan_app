package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FuelUnit
import com.example.data.PrescriptionCategory
import com.example.data.Receipt
import com.example.data.ReceiptType
import com.example.data.WarrantyStatus
import com.example.data.evaluateWarrantyStatus
import com.example.data.formatCurrency
import com.example.data.formatFuelPrice
import com.example.data.formatFuelVolume
import com.example.data.formatMonthLabel
import com.example.data.formatMonthYearLabel
import com.example.ui.LedgerUiState
import com.example.ui.theme.EyeCareIndigo
import com.example.ui.theme.FuelAmber
import com.example.ui.theme.FuelAmberSoft
import com.example.ui.theme.GrocerySage
import com.example.ui.theme.MiscSlate
import com.example.ui.theme.RxViolet
import com.example.ui.theme.TransitBlue
import com.example.ui.theme.WarrantyTeal
import com.example.ui.theme.WarrantyTealDark
import com.example.ui.theme.WarrantyTealSoft
import com.example.ui.theme.monoAmountStyle

private enum class GasLocationDimension(val label: String) {
    REGION("Region"),
    PROVINCE_STATE("Province / State"),
    COUNTRY("Country")
}

private enum class GroceryExploreDimension(val label: String) {
    STORE("Store"),
    SEASON("Season"),
    MONTH("Month"),
    YEAR("Year"),
    REGION("Region"),
    PERSON("Person")
}

private data class GasLocationStat(
    val label: String,
    val avgPricePerLiter: Double,
    val avgPricePerGallon: Double,
    val totalSpend: Double,
    val fillUpCount: Int
)

private data class GroceryGroupStat(
    val label: String,
    val totalSpend: Double,
    val visits: Int
)

private data class MonthlySpendPoint(
    val label: String,
    val gas: Double,
    val grocery: Double,
    val transit: Double,
    val rx: Double,
    val warranty: Double,
    val misc: Double
) {
    val total: Double get() = gas + grocery + transit + rx + warranty + misc
}

@Composable
fun InsightsScreen(
    uiState: LedgerUiState,
    modifier: Modifier = Modifier
) {
    val receipts = (uiState as? LedgerUiState.Success)?.receipts.orEmpty()
    var showMetricFuel by remember { mutableStateOf(true) }
    var gasLocationDim by remember { mutableStateOf(GasLocationDimension.REGION) }
    var groceryDim by remember { mutableStateOf(GroceryExploreDimension.STORE) }

    val gasReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.GAS } }
    val groceryReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.GROCERY } }
    val transitReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.TRANSIT } }
    val rxReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.PRESCRIPTION } }
    val warrantyReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.WARRANTY } }
    val miscReceipts = remember(receipts) { receipts.filter { it.parsedType == ReceiptType.MISC } }

    val pharmacyRxReceipts = remember(rxReceipts) { rxReceipts.filter { it.parsedPrescriptionCategory == PrescriptionCategory.PHARMACY } }
    val eyeCareRxReceipts = remember(rxReceipts) { rxReceipts.filter { it.parsedPrescriptionCategory == PrescriptionCategory.EYE_CARE } }

    val totalSpend = remember(receipts) { receipts.sumOf { it.total } }
    val gasSpend = remember(gasReceipts) { gasReceipts.sumOf { it.total } }
    val grocerySpend = remember(groceryReceipts) { groceryReceipts.sumOf { it.total } }
    val transitSpend = remember(transitReceipts) { transitReceipts.sumOf { it.total } }
    val rxSpend = remember(rxReceipts) { rxReceipts.sumOf { it.total } }
    val warrantySpend = remember(warrantyReceipts) { warrantyReceipts.sumOf { it.total } }
    val miscSpend = remember(miscReceipts) { miscReceipts.sumOf { it.total } }

    val totalLiters = remember(gasReceipts) { gasReceipts.sumOf { it.volumeInLiters } }
    val totalGallons = remember(gasReceipts) { gasReceipts.sumOf { it.volumeInGallons } }
    val avgPpl = remember(gasReceipts) {
        val valid = gasReceipts.map { it.normalizedPricePerLiter }.filter { it > 0.0 }
        if (valid.isNotEmpty()) valid.average() else 0.0
    }
    val avgPpg = remember(gasReceipts) {
        val valid = gasReceipts.map { it.normalizedPricePerGallon }.filter { it > 0.0 }
        if (valid.isNotEmpty()) valid.average() else 0.0
    }

    val gasByLocation = remember(gasReceipts, gasLocationDim) {
        gasReceipts
            .groupBy { r ->
                val raw = when (gasLocationDim) {
                    GasLocationDimension.REGION -> r.region
                    GasLocationDimension.PROVINCE_STATE -> r.provinceState
                    GasLocationDimension.COUNTRY -> r.country
                }
                raw.trim().ifBlank { "Unspecified" }
            }
            .map { (label, list) ->
                val validL = list.map { it.normalizedPricePerLiter }.filter { it > 0.0 }
                val validG = list.map { it.normalizedPricePerGallon }.filter { it > 0.0 }
                GasLocationStat(
                    label = label,
                    avgPricePerLiter = if (validL.isNotEmpty()) validL.average() else 0.0,
                    avgPricePerGallon = if (validG.isNotEmpty()) validG.average() else 0.0,
                    totalSpend = list.sumOf { it.total },
                    fillUpCount = list.size
                )
            }
            .sortedWith(
                compareBy<GasLocationStat> { it.label == "Unspecified" }
                    .thenBy { if (it.avgPricePerLiter > 0.0) it.avgPricePerLiter else Double.MAX_VALUE }
            )
    }

    val groceryGroups = remember(groceryReceipts, groceryDim) {
        groceryReceipts
            .groupBy { r ->
                when (groceryDim) {
                    GroceryExploreDimension.STORE -> r.merchantName.trim().ifBlank { "Unknown Store" }
                    GroceryExploreDimension.SEASON -> r.season.label
                    GroceryExploreDimension.MONTH -> if (r.yearMonthString.isNotBlank()) formatMonthYearLabel(r.yearMonthString) else "Unknown"
                    GroceryExploreDimension.YEAR -> r.yearString.ifBlank { "Unknown" }
                    GroceryExploreDimension.REGION -> r.region.trim().ifBlank { "Unspecified" }
                    GroceryExploreDimension.PERSON -> buildString {
                        if (r.buyerInitials.isNotBlank()) append(r.buyerInitials)
                        if (r.buyerName.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(r.buyerName)
                        }
                    }.ifBlank { "Unassigned" }
                }
            }
            .map { (label, list) ->
                GroceryGroupStat(
                    label = label,
                    totalSpend = list.sumOf { it.total },
                    visits = list.size
                )
            }
            .sortedByDescending { it.totalSpend }
            .take(8)
    }

    val transitProviders = remember(transitReceipts) {
        transitReceipts
            .groupBy { it.merchantName.trim().ifBlank { "Unknown Provider" } }
            .map { (label, list) ->
                GroceryGroupStat(
                    label = label,
                    totalSpend = list.sumOf { it.total },
                    visits = list.size
                )
            }
            .sortedByDescending { it.totalSpend }
            .take(8)
    }

    val rxByYear = remember(rxReceipts) {
        rxReceipts
            .groupBy { it.yearString.ifBlank { "Unknown" } }
            .entries
            .sortedByDescending { it.key }
            .map { (year, list) ->
                GroceryGroupStat(
                    label = "Tax Year $year",
                    totalSpend = list.sumOf { it.total },
                    visits = list.size
                )
            }
    }

    val miscByCategory = remember(miscReceipts) {
        miscReceipts
            .groupBy { it.customCategory.trim().ifBlank { "Uncategorized" }.lowercase() }
            .values
            .map { list ->
                val displayCat = list.first().customCategory.trim().ifBlank { "Uncategorized" }
                GroceryGroupStat(
                    label = displayCat,
                    totalSpend = list.sumOf { it.total },
                    visits = list.size
                )
            }
            .sortedByDescending { it.totalSpend }
            .take(8)
    }

    val monthlyTrend = remember(receipts) {
        receipts
            .filter { it.purchaseDate.length >= 7 }
            .groupBy { it.purchaseDate.substring(0, 7) }
            .toSortedMap()
            .entries
            .toList()
            .takeLast(6)
            .map { (month, list) ->
                MonthlySpendPoint(
                    label = formatMonthLabel(month),
                    gas = list.filter { it.parsedType == ReceiptType.GAS }.sumOf { it.total },
                    grocery = list.filter { it.parsedType == ReceiptType.GROCERY }.sumOf { it.total },
                    transit = list.filter { it.parsedType == ReceiptType.TRANSIT }.sumOf { it.total },
                    rx = list.filter { it.parsedType == ReceiptType.PRESCRIPTION }.sumOf { it.total },
                    warranty = list.filter { it.parsedType == ReceiptType.WARRANTY }.sumOf { it.total },
                    misc = list.filter { it.parsedType == ReceiptType.MISC }.sumOf { it.total }
                )
            }
    }

    val topCategories = remember(groceryReceipts) {
        groceryReceipts
            .flatMap { it.lineItems }
            .groupBy { it.itemCategory.ifBlank { "Other" } }
            .mapValues { (_, items) -> items.sumOf { it.lineTotal } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
    }

    val topMerchants = remember(receipts) {
        receipts
            .groupBy { it.merchantName.ifBlank { "Unknown" } }
            .mapValues { (_, list) -> list.sumOf { it.total } to list.size }
            .entries
            .sortedByDescending { it.value.first }
            .take(5)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Spending Insights",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Gas, grocery, transit, Rx, warranties & misc across ${receipts.size} receipts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (receipts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Analytics will appear here",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Scan or add receipts to compare fuel prices by region, seasonal grocery spend, transit providers, annual Rx & eye care tax totals, warranties, and miscellaneous categories.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                // Donut breakdown card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            val gasSweep = if (totalSpend > 0.0) (gasSpend / totalSpend * 360.0).toFloat() else 0f
                            val grocerySweep = if (totalSpend > 0.0) (grocerySpend / totalSpend * 360.0).toFloat() else 0f
                            val transitSweep = if (totalSpend > 0.0) (transitSpend / totalSpend * 360.0).toFloat() else 0f
                            val rxSweep = if (totalSpend > 0.0) (rxSpend / totalSpend * 360.0).toFloat() else 0f
                            val warrantySweep = if (totalSpend > 0.0) (warrantySpend / totalSpend * 360.0).toFloat() else 0f
                            val miscSweep = if (totalSpend > 0.0) (360f - gasSweep - grocerySweep - transitSweep - rxSweep - warrantySweep).coerceAtLeast(0f) else 0f
                            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            Box(
                                modifier = Modifier.size(124.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 18.dp.toPx()
                                    val diameter = minOf(size.width, size.height) - strokeWidth
                                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                                    val arcSize = Size(diameter, diameter)

                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth)
                                    )
                                    if (totalSpend > 0.0) {
                                        var angle = -90f
                                        if (gasSweep > 0f) {
                                            drawArc(
                                                color = FuelAmber,
                                                startAngle = angle,
                                                sweepAngle = gasSweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                            angle += gasSweep
                                        }
                                        if (grocerySweep > 0f) {
                                            drawArc(
                                                color = GrocerySage,
                                                startAngle = angle,
                                                sweepAngle = grocerySweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                            angle += grocerySweep
                                        }
                                        if (transitSweep > 0f) {
                                            drawArc(
                                                color = TransitBlue,
                                                startAngle = angle,
                                                sweepAngle = transitSweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                            angle += transitSweep
                                        }
                                        if (rxSweep > 0f) {
                                            drawArc(
                                                color = RxViolet,
                                                startAngle = angle,
                                                sweepAngle = rxSweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                            angle += rxSweep
                                        }
                                        if (warrantySweep > 0f) {
                                            drawArc(
                                                color = WarrantyTeal,
                                                startAngle = angle,
                                                sweepAngle = warrantySweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                            angle += warrantySweep
                                        }
                                        if (miscSweep > 0f) {
                                            drawArc(
                                                color = MiscSlate,
                                                startAngle = angle,
                                                sweepAngle = miscSweep,
                                                useCenter = false,
                                                topLeft = topLeft,
                                                size = arcSize,
                                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                            )
                                        }
                                    }
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Total",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatCurrency(totalSpend),
                                        style = monoAmountStyle(13.5f, FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LegendItem(
                                    color = FuelAmber,
                                    label = "Gas & Fuel",
                                    value = formatCurrency(gasSpend),
                                    sub = "${gasReceipts.size} receipts"
                                )
                                LegendItem(
                                    color = GrocerySage,
                                    label = "Groceries",
                                    value = formatCurrency(grocerySpend),
                                    sub = "${groceryReceipts.size} receipts"
                                )
                                LegendItem(
                                    color = TransitBlue,
                                    label = "Transit & Ferry",
                                    value = formatCurrency(transitSpend),
                                    sub = "${transitReceipts.size} receipts"
                                )
                                if (rxReceipts.isNotEmpty()) {
                                    LegendItem(
                                        color = RxViolet,
                                        label = "Prescriptions & Eye Care",
                                        value = formatCurrency(rxSpend),
                                        sub = "${rxReceipts.size} receipts"
                                    )
                                }
                                if (warrantyReceipts.isNotEmpty()) {
                                    LegendItem(
                                        color = WarrantyTeal,
                                        label = "Warranties",
                                        value = formatCurrency(warrantySpend),
                                        sub = "${warrantyReceipts.size} receipts"
                                    )
                                }
                                if (miscReceipts.isNotEmpty()) {
                                    LegendItem(
                                        color = MiscSlate,
                                        label = "Miscellaneous",
                                        value = formatCurrency(miscSpend),
                                        sub = "${miscReceipts.size} receipts"
                                    )
                                }
                            }
                        }
                    }
                }

                // Fuel KPIs with unit toggle
                if (gasReceipts.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Fuel Averages", style = MaterialTheme.typography.titleSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = showMetricFuel,
                                        onClick = { showMetricFuel = true },
                                        label = { Text("L / $/L") },
                                        modifier = Modifier.testTag("insights_fuel_metric")
                                    )
                                    FilterChip(
                                        selected = !showMetricFuel,
                                        onClick = { showMetricFuel = false },
                                        label = { Text("gal / $/gal") },
                                        modifier = Modifier.testTag("insights_fuel_imperial")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                KpiMiniCard(
                                    icon = Icons.Rounded.LocalGasStation,
                                    tint = FuelAmber,
                                    label = if (showMetricFuel) "Avg Price / L" else "Avg Price / Gal",
                                    value = if (showMetricFuel) formatFuelPrice(avgPpl, FuelUnit.L) else formatFuelPrice(avgPpg, FuelUnit.GAL),
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMiniCard(
                                    icon = Icons.Rounded.LocalGasStation,
                                    tint = FuelAmber,
                                    label = if (showMetricFuel) "Total Liters" else "Total Gallons",
                                    value = if (showMetricFuel) formatFuelVolume(totalLiters, FuelUnit.L) else formatFuelVolume(totalGallons, FuelUnit.GAL),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Gas Prices by Location Comparison
                    if (gasByLocation.isNotEmpty()) {
                        val pricedEntries = gasByLocation.filter { it.avgPricePerLiter > 0.0 && it.label != "Unspecified" }
                        val lowestPrice = pricedEntries.minOfOrNull { it.avgPricePerLiter }
                        val highestPrice = if (pricedEntries.size > 1) pricedEntries.maxOfOrNull { it.avgPricePerLiter } else null

                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Place, contentDescription = null, tint = FuelAmber, modifier = Modifier.size(20.dp))
                                        Text("Gas Prices by Location", style = MaterialTheme.typography.titleMedium)
                                    }

                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GasLocationDimension.entries.forEach { dim ->
                                            FilterChip(
                                                selected = gasLocationDim == dim,
                                                onClick = { gasLocationDim = dim },
                                                label = { Text(dim.label) },
                                                modifier = Modifier.testTag("insights_gas_loc_${dim.name.lowercase()}")
                                            )
                                        }
                                    }

                                    gasByLocation.forEach { entry ->
                                        val isLowest = lowestPrice != null && entry.label != "Unspecified" && entry.avgPricePerLiter == lowestPrice && pricedEntries.size > 1
                                        val isHighest = highestPrice != null && entry.label != "Unspecified" && entry.avgPricePerLiter == highestPrice && highestPrice != lowestPrice
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = entry.label,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (isLowest) {
                                                        PriceBadge("Lowest", GrocerySage)
                                                    } else if (isHighest) {
                                                        PriceBadge("Highest", FuelAmber)
                                                    }
                                                }
                                                Text(
                                                    text = "${entry.fillUpCount} fill-ups · ${formatCurrency(entry.totalSpend)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = if (showMetricFuel) {
                                                        formatFuelPrice(entry.avgPricePerLiter, FuelUnit.L)
                                                    } else {
                                                        formatFuelPrice(entry.avgPricePerGallon, FuelUnit.GAL)
                                                    },
                                                    style = monoAmountStyle(14.5f, FontWeight.Bold),
                                                    color = if (isLowest) GrocerySage else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (showMetricFuel) {
                                                        formatFuelPrice(entry.avgPricePerGallon, FuelUnit.GAL)
                                                    } else {
                                                        formatFuelPrice(entry.avgPricePerLiter, FuelUnit.L)
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Grocery Spend Explorer
                if (groceryReceipts.isNotEmpty()) {
                    val maxGroup = groceryGroups.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ShoppingBasket, contentDescription = null, tint = GrocerySage, modifier = Modifier.size(20.dp))
                                    Text("Grocery Spend Explorer", style = MaterialTheme.typography.titleMedium)
                                }

                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GroceryExploreDimension.entries.forEach { dim ->
                                        FilterChip(
                                            selected = groceryDim == dim,
                                            onClick = { groceryDim = dim },
                                            label = { Text(dim.label) },
                                            modifier = Modifier.testTag("insights_groc_dim_${dim.name.lowercase()}")
                                        )
                                    }
                                }

                                groceryGroups.forEach { group ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = group.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${group.visits} ${if (group.visits == 1) "trip" else "trips"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatCurrency(group.totalSpend),
                                                style = monoAmountStyle(14f, FontWeight.SemiBold)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (group.totalSpend / maxGroup).toFloat().coerceIn(0f, 1f) },
                                            color = GrocerySage,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Transit & Ferry Breakdown
                if (transitReceipts.isNotEmpty()) {
                    val maxProv = transitProviders.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, tint = TransitBlue, modifier = Modifier.size(20.dp))
                                    Text("Transit & Ferry Breakdown", style = MaterialTheme.typography.titleMedium)
                                }
                                transitProviders.forEach { provider ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = provider.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${provider.visits} ${if (provider.visits == 1) "trip" else "trips"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatCurrency(provider.totalSpend),
                                                style = monoAmountStyle(14f, FontWeight.SemiBold)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (provider.totalSpend / maxProv).toFloat().coerceIn(0f, 1f) },
                                            color = TransitBlue,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Prescriptions Tax Years Breakdown
                if (rxByYear.isNotEmpty()) {
                    val maxRxYear = rxByYear.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Medication, contentDescription = null, tint = RxViolet, modifier = Modifier.size(20.dp))
                                    Text("Prescriptions & Eye Care by Tax Year", style = MaterialTheme.typography.titleMedium)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = RxViolet.copy(alpha = 0.08f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Rounded.Medication, contentDescription = null, tint = RxViolet, modifier = Modifier.size(14.dp))
                                                Text("Pharmacy", style = MaterialTheme.typography.labelSmall, color = RxViolet)
                                            }
                                            Text(formatCurrency(pharmacyRxReceipts.sumOf { it.total }), style = monoAmountStyle(14f, FontWeight.Bold), color = RxViolet)
                                            Text("${pharmacyRxReceipts.size} ${if (pharmacyRxReceipts.size == 1) "receipt" else "receipts"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = EyeCareIndigo.copy(alpha = 0.08f),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = EyeCareIndigo, modifier = Modifier.size(14.dp))
                                                Text("Eye Care", style = MaterialTheme.typography.labelSmall, color = EyeCareIndigo)
                                            }
                                            Text(formatCurrency(eyeCareRxReceipts.sumOf { it.total }), style = monoAmountStyle(14f, FontWeight.Bold), color = EyeCareIndigo)
                                            Text("${eyeCareRxReceipts.size} ${if (eyeCareRxReceipts.size == 1) "receipt" else "receipts"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                                rxByYear.forEach { yr ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = yr.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "${yr.visits} ${if (yr.visits == 1) "receipt" else "receipts"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatCurrency(yr.totalSpend),
                                                style = monoAmountStyle(14f, FontWeight.SemiBold)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (yr.totalSpend / maxRxYear).toFloat().coerceIn(0f, 1f) },
                                            color = RxViolet,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Warranty Coverage Overview
                if (warrantyReceipts.isNotEmpty()) {
                    val statuses = warrantyReceipts.map { evaluateWarrantyStatus(it) }
                    val activeCount = statuses.count { it == WarrantyStatus.ACTIVE }
                    val expiringCount = statuses.count { it == WarrantyStatus.EXPIRING_SOON }
                    val lifetimeCount = statuses.count { it == WarrantyStatus.LIFETIME }
                    val expiredCount = statuses.count { it == WarrantyStatus.EXPIRED }
                    val protectedCount = activeCount + expiringCount + lifetimeCount
                    val coveredFraction = (protectedCount.toFloat() / warrantyReceipts.size.toFloat()).coerceIn(0f, 1f)

                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("insights_warranty_overview_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = WarrantyTeal, modifier = Modifier.size(20.dp))
                                        Text("Warranty Coverage Overview", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        text = formatCurrency(warrantySpend),
                                        style = monoAmountStyle(15f, FontWeight.Bold),
                                        color = WarrantyTealDark
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    WarrantyStatMiniTile("Active", activeCount, WarrantyTealSoft, WarrantyTealDark, Modifier.weight(1f))
                                    WarrantyStatMiniTile("Expiring", expiringCount, FuelAmberSoft, FuelAmber, Modifier.weight(1f))
                                    WarrantyStatMiniTile("Lifetime", lifetimeCount, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                                    WarrantyStatMiniTile("Expired", expiredCount, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Currently Covered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("$protectedCount of ${warrantyReceipts.size} items", style = MaterialTheme.typography.labelSmall, color = WarrantyTealDark, fontWeight = FontWeight.SemiBold)
                                    }
                                    LinearProgressIndicator(
                                        progress = { coveredFraction },
                                        color = WarrantyTeal,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }

                // Miscellaneous Categories Breakdown
                if (miscByCategory.isNotEmpty()) {
                    val maxMisc = miscByCategory.maxOfOrNull { it.totalSpend }?.coerceAtLeast(1.0) ?: 1.0
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Category, contentDescription = null, tint = MiscSlate, modifier = Modifier.size(20.dp))
                                    Text("Miscellaneous by Category", style = MaterialTheme.typography.titleMedium)
                                }
                                miscByCategory.forEach { cat ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cat.label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${cat.visits} ${if (cat.visits == 1) "receipt" else "receipts"}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = formatCurrency(cat.totalSpend),
                                                style = monoAmountStyle(14f, FontWeight.SemiBold)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (cat.totalSpend / maxMisc).toFloat().coerceIn(0f, 1f) },
                                            color = MiscSlate,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Monthly Spend Bar Chart
                if (monthlyTrend.isNotEmpty()) {
                    item {
                        val maxMonth = monthlyTrend.maxOf { it.total }.coerceAtLeast(1.0)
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
                                Text(
                                    text = "Monthly Spend Trend",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    monthlyTrend.forEach { point ->
                                        val monthTotal = point.total
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom
                                        ) {
                                            Text(
                                                text = "$${monthTotal.toInt()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Canvas(
                                                modifier = Modifier
                                                    .size(width = 26.dp, height = 100.dp)
                                            ) {
                                                val totalH = (monthTotal / maxMonth).toFloat() * size.height
                                                val miscH = if (monthTotal > 0) (point.misc / monthTotal).toFloat() * totalH else 0f
                                                val warrantyH = if (monthTotal > 0) (point.warranty / monthTotal).toFloat() * totalH else 0f
                                                val rxH = if (monthTotal > 0) (point.rx / monthTotal).toFloat() * totalH else 0f
                                                val transitH = if (monthTotal > 0) (point.transit / monthTotal).toFloat() * totalH else 0f
                                                val grocH = if (monthTotal > 0) (point.grocery / monthTotal).toFloat() * totalH else 0f
                                                val gasH = (totalH - grocH - transitH - rxH - warrantyH - miscH).coerceAtLeast(0f)
                                                val cr = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                                var yBottom = size.height
                                                if (miscH > 0f) {
                                                    drawRoundRect(
                                                        color = MiscSlate,
                                                        topLeft = Offset(0f, yBottom - miscH),
                                                        size = Size(size.width, miscH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                    yBottom -= miscH
                                                }
                                                if (warrantyH > 0f) {
                                                    drawRoundRect(
                                                        color = WarrantyTeal,
                                                        topLeft = Offset(0f, yBottom - warrantyH),
                                                        size = Size(size.width, warrantyH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                    yBottom -= warrantyH
                                                }
                                                if (rxH > 0f) {
                                                    drawRoundRect(
                                                        color = RxViolet,
                                                        topLeft = Offset(0f, yBottom - rxH),
                                                        size = Size(size.width, rxH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                    yBottom -= rxH
                                                }
                                                if (transitH > 0f) {
                                                    drawRoundRect(
                                                        color = TransitBlue,
                                                        topLeft = Offset(0f, yBottom - transitH),
                                                        size = Size(size.width, transitH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                    yBottom -= transitH
                                                }
                                                if (grocH > 0f) {
                                                    drawRoundRect(
                                                        color = GrocerySage,
                                                        topLeft = Offset(0f, yBottom - grocH),
                                                        size = Size(size.width, grocH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                    yBottom -= grocH
                                                }
                                                if (gasH > 0f) {
                                                    drawRoundRect(
                                                        color = FuelAmber,
                                                        topLeft = Offset(0f, yBottom - gasH),
                                                        size = Size(size.width, gasH.coerceAtLeast(3f)),
                                                        cornerRadius = cr
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = point.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Top Grocery Categories
                if (topCategories.isNotEmpty()) {
                    val maxCat = topCategories.first().value.coerceAtLeast(1.0)
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ShoppingBasket, contentDescription = null, tint = GrocerySage, modifier = Modifier.size(20.dp))
                                    Text("Top Grocery Categories", style = MaterialTheme.typography.titleMedium)
                                }
                                topCategories.forEach { (cat, sum) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(cat, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                formatCurrency(sum),
                                                style = monoAmountStyle(14f, FontWeight.SemiBold)
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { (sum / maxCat).toFloat().coerceIn(0f, 1f) },
                                            color = GrocerySage,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Top Stores
                if (topMerchants.isNotEmpty()) {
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Text("Top Merchants", style = MaterialTheme.typography.titleMedium)
                                }
                                topMerchants.forEach { (store, stats) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = store,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${stats.second} ${if (stats.second == 1) "visit" else "visits"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = formatCurrency(stats.first),
                                            style = monoAmountStyle(14.5f, FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    value: String,
    sub: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, style = monoAmountStyle(16f, FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun KpiMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = monoAmountStyle(18f, FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun WarrantyStatMiniTile(
    label: String,
    count: Int,
    bgColor: Color,
    fgColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(count.toString(), style = monoAmountStyle(16f, FontWeight.Bold), color = fgColor)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
