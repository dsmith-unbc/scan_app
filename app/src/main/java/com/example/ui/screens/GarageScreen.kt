package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DistanceUnit
import com.example.data.FUEL_GRADES
import com.example.data.FuelUnit
import com.example.data.Receipt
import com.example.data.Vehicle
import com.example.data.VehicleFuelStats
import com.example.data.computeVehicleStats
import com.example.data.formatCurrency
import com.example.data.formatDisplayDate
import com.example.data.formatDistance
import com.example.data.formatFuelPrice
import com.example.data.formatFuelVolume
import com.example.ui.LedgerUiState
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPine
import com.example.ui.theme.EmeraldPineDeep
import com.example.ui.theme.FuelAmber
import com.example.ui.theme.FuelAmberSoft
import com.example.ui.theme.monoAmountStyle
import java.util.Locale

@Composable
fun GarageScreen(
    vehicles: List<Vehicle>,
    uiState: LedgerUiState,
    onSaveVehicle: (Vehicle, () -> Unit) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onOpenReceipt: (Receipt) -> Unit,
    modifier: Modifier = Modifier
) {
    val allReceipts = (uiState as? LedgerUiState.Success)?.receipts.orEmpty()
    var selectedVehicleId by remember(vehicles) {
        mutableStateOf<String?>(vehicles.firstOrNull()?.id)
    }
    var showDialog by remember { mutableStateOf(false) }
    var editingVehicle by remember { mutableStateOf<Vehicle?>(null) }
    var deleteCandidate by remember { mutableStateOf<Vehicle?>(null) }
    var displayMetric by remember { mutableStateOf<Boolean?>(null) } // null = follow car preference

    val activeVehicle = vehicles.firstOrNull { it.id == selectedVehicleId } ?: vehicles.firstOrNull()
    val stats: VehicleFuelStats? = remember(activeVehicle, allReceipts) {
        activeVehicle?.let { computeVehicleStats(it, allReceipts) }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Garage",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${vehicles.size} ${if (vehicles.size == 1) "vehicle" else "vehicles"} tracked",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingVehicle = null
                            showDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("garage_add_vehicle_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Car")
                    }
                }
            }

            if (vehicles.isEmpty()) {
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(FuelAmberSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.DirectionsCar,
                                    contentDescription = null,
                                    tint = FuelAmber,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text("Build your Garage", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Add your vehicles to link gas receipts and track total fuel cost, distance traveled, L/100km or MPG, and average $/L or $/gal.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedButton(
                                onClick = {
                                    editingVehicle = null
                                    showDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add First Vehicle")
                            }
                        }
                    }
                }
            } else {
                // Vehicle Selector Chips
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        vehicles.forEach { car ->
                            FilterChip(
                                selected = activeVehicle?.id == car.id,
                                onClick = {
                                    selectedVehicleId = car.id
                                    displayMetric = null
                                },
                                label = { Text(car.name, maxLines = 1) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DirectionsCar,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("garage_car_chip_${car.id}")
                            )
                        }
                    }
                }

                // Active Vehicle Telemetry Dashboard
                if (activeVehicle != null && stats != null) {
                    val useMetric = displayMetric ?: (activeVehicle.distanceUnit == DistanceUnit.KM)
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(Brush.linearGradient(listOf(EmeraldPine, EmeraldPineDeep)))
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeVehicle.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val sub = listOfNotNull(
                                            activeVehicle.year.takeIf { it > 0 }?.toString(),
                                            activeVehicle.make.ifBlank { null },
                                            activeVehicle.model.ifBlank { null },
                                            activeVehicle.licensePlate.ifBlank { null }
                                        ).joinToString(" • ")
                                        Text(
                                            text = sub.ifBlank { "${stats.fillUpCount} recorded fill-ups" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.72f)
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                editingVehicle = activeVehicle
                                                showDialog = true
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Edit vehicle",
                                                tint = Color.White.copy(alpha = 0.9f)
                                            )
                                        }
                                        IconButton(onClick = { deleteCandidate = activeVehicle }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete vehicle",
                                                tint = Color(0xFFFFB4AB)
                                            )
                                        }
                                    }
                                }

                                // Metric / Imperial Toggle
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    UnitToggleChip(
                                        label = "Metric (L/100km • km)",
                                        selected = useMetric,
                                        onClick = { displayMetric = true }
                                    )
                                    UnitToggleChip(
                                        label = "Imperial (MPG • mi)",
                                        selected = !useMetric,
                                        onClick = { displayMetric = false }
                                    )
                                }

                                // 2x2 Stats Grid
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GarageStatTile(
                                        label = "Total Gas Cost",
                                        value = formatCurrency(stats.totalGasCost),
                                        sub = "${stats.fillUpCount} fill-ups",
                                        modifier = Modifier.weight(1f)
                                    )
                                    GarageStatTile(
                                        label = if (useMetric) "Efficiency (L/100km)" else "Efficiency (MPG)",
                                        value = if (useMetric) {
                                            if (stats.litersPer100Km > 0) String.format(Locale.US, "%.2f", stats.litersPer100Km) else "—"
                                        } else {
                                            if (stats.mpg > 0) String.format(Locale.US, "%.1f", stats.mpg) else "—"
                                        },
                                        sub = if (useMetric) {
                                            if (stats.mpg > 0) String.format(Locale.US, "≈ %.1f MPG", stats.mpg) else "Add distance or 2+ odometers"
                                        } else {
                                            if (stats.litersPer100Km > 0) String.format(Locale.US, "≈ %.2f L/100km", stats.litersPer100Km) else "Add distance or 2+ odometers"
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    GarageStatTile(
                                        label = "Distance Traveled",
                                        value = if (useMetric) {
                                            formatDistance(stats.totalDistanceKm, DistanceUnit.KM)
                                        } else {
                                            formatDistance(stats.totalDistanceMiles, DistanceUnit.MI)
                                        },
                                        sub = if (useMetric) {
                                            if (stats.totalDistanceMiles > 0) String.format(Locale.US, "≈ %,.0f mi", stats.totalDistanceMiles) else "Log odo or trip"
                                        } else {
                                            if (stats.totalDistanceKm > 0) String.format(Locale.US, "≈ %,.0f km", stats.totalDistanceKm) else "Log odo or trip"
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    GarageStatTile(
                                        label = if (useMetric) "Avg Cost / Liter" else "Avg Cost / Gallon",
                                        value = if (useMetric) {
                                            formatFuelPrice(stats.avgPricePerLiter, FuelUnit.L)
                                        } else {
                                            formatFuelPrice(stats.avgPricePerGallon, FuelUnit.GAL)
                                        },
                                        sub = if (useMetric) {
                                            formatFuelVolume(stats.totalLiters, FuelUnit.L)
                                        } else {
                                            formatFuelVolume(stats.totalGallons, FuelUnit.GAL)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Fill-up History for selected car
                    item {
                        Text(
                            text = "${activeVehicle.name} Fill-Up History (${stats.receipts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }

                    if (stats.receipts.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = FuelAmber)
                                    Text(
                                        text = "No gas receipts assigned to ${activeVehicle.name} yet. Pick this car when saving a gas receipt to start tracking mileage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(items = stats.receipts, key = { it.id }) { receipt ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenReceipt(receipt) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(FuelAmberSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.LocalGasStation,
                                            contentDescription = null,
                                            tint = FuelAmber,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = receipt.merchantName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val details = buildList {
                                            add(formatDisplayDate(receipt.purchaseDate))
                                            if (receipt.effectiveFuelVolume > 0) {
                                                add(formatFuelVolume(receipt.effectiveFuelVolume, receipt.parsedFuelUnit))
                                            }
                                            if (receipt.odometer > 0.0) {
                                                add(formatDistance(receipt.odometer, receipt.parsedDistanceUnit))
                                            }
                                            if (receipt.distanceTraveled > 0.0) {
                                                add("+${formatDistance(receipt.distanceTraveled, receipt.parsedDistanceUnit)}")
                                            }
                                        }.joinToString(" • ")
                                        Text(
                                            text = details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (receipt.locationSummary.isNotBlank()) {
                                            Text(
                                                text = receipt.locationSummary,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatCurrency(receipt.total),
                                            style = monoAmountStyle(15f, FontWeight.Bold)
                                        )
                                        Text(
                                            text = formatFuelPrice(receipt.effectivePricePerUnit, receipt.parsedFuelUnit),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FuelAmber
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

    if (showDialog) {
        VehicleEditorDialog(
            initial = editingVehicle,
            onDismiss = { showDialog = false },
            onSave = { saved ->
                onSaveVehicle(saved) {
                    showDialog = false
                }
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Remove Vehicle?") },
            text = { Text("Remove \"${target.name}\" from your Garage? Linked gas receipts will remain in your ledger.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVehicle(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun UnitToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmeraldBright.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) EmeraldBright else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun GarageStatTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = monoAmountStyle(17f, FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldBright.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VehicleEditorDialog(
    initial: Vehicle?,
    onDismiss: () -> Unit,
    onSave: (Vehicle) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var make by remember { mutableStateOf(initial?.make.orEmpty()) }
    var model by remember { mutableStateOf(initial?.model.orEmpty()) }
    var yearText by remember { mutableStateOf(initial?.year?.takeIf { it > 0 }?.toString().orEmpty()) }
    var plate by remember { mutableStateOf(initial?.licensePlate.orEmpty()) }
    var distUnit by remember { mutableStateOf(initial?.distanceUnit ?: DistanceUnit.KM) }
    var fuelUnit by remember { mutableStateOf(initial?.fuelUnit ?: FuelUnit.L) }
    var grade by remember { mutableStateOf(initial?.defaultFuelGrade ?: "Regular 87") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Vehicle" else "Edit Vehicle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Nickname / Label *") },
                    placeholder = { Text("e.g. 2022 Honda Civic") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = make,
                        onValueChange = { make = it.take(50) },
                        label = { Text("Make") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it.take(50) },
                        label = { Text("Model") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Year") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = plate,
                        onValueChange = { plate = it.take(20) },
                        label = { Text("Plate") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Text("Preferred Distance Unit", style = MaterialTheme.typography.labelMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    DistanceUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = distUnit == unit,
                            onClick = { distUnit = unit },
                            shape = SegmentedButtonDefaults.itemShape(idx, DistanceUnit.entries.size)
                        ) { Text(if (unit == DistanceUnit.KM) "km (L/100km)" else "miles (MPG)") }
                    }
                }
                Text("Preferred Fuel Unit", style = MaterialTheme.typography.labelMedium)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    FuelUnit.entries.forEachIndexed { idx, unit ->
                        SegmentedButton(
                            selected = fuelUnit == unit,
                            onClick = { fuelUnit = unit },
                            shape = SegmentedButtonDefaults.itemShape(idx, FuelUnit.entries.size)
                        ) { Text(if (unit == FuelUnit.L) "Liters ($/L)" else "Gallons ($/gal)") }
                    }
                }
                Text("Default Fuel Grade", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FUEL_GRADES.forEach { g ->
                        FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text(g) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val yearLong = yearText.toLongOrNull() ?: 0L
                    onSave(
                        Vehicle(
                            id = initial?.id.orEmpty(),
                            name = name.trim(),
                            make = make.trim(),
                            model = model.trim(),
                            year = if (yearLong in 1900L..2100L) yearLong else 0L,
                            licensePlate = plate.trim().uppercase(Locale.US),
                            preferredDistanceUnit = distUnit.wireValue,
                            preferredFuelUnit = fuelUnit.wireValue,
                            defaultFuelGrade = grade
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text(if (initial == null) "Add Car" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
