package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Household
import com.example.data.PrescriptionCategory
import com.example.data.Receipt
import com.example.data.ReceiptSource
import com.example.data.ReceiptType
import com.example.data.WarrantyStatus
import com.example.data.daysUntilWarrantyExpiry
import com.example.data.evaluateWarrantyStatus
import com.example.data.formatCurrency
import com.example.data.formatDisplayDate
import com.example.data.formatDistance
import com.example.data.formatFuelPrice
import com.example.data.formatFuelVolume
import com.example.data.formatMonthYearLabel
import com.example.data.formatWarrantyTerm
import com.example.data.VaultGroup
import com.example.ui.components.vaultGroupColor
import com.example.ui.GasSortMode
import com.example.ui.GrocerySortMode
import com.example.ui.LedgerUiState
import com.example.ui.MiscSortMode
import com.example.ui.PrescriptionSortMode
import com.example.ui.PrescriptionSubFilter
import com.example.ui.ReceiptFilter
import com.example.ui.TransitSortMode
import com.example.ui.WarrantySortMode
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPine
import com.example.ui.theme.EmeraldPineDeep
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
import com.example.ui.theme.WarrantyTealDark
import com.example.ui.theme.WarrantyTealSoft
import com.example.ui.theme.monoAmountStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    userEmail: String?,
    searchQuery: String,
    selectedFilter: ReceiptFilter,
    gasSortMode: GasSortMode,
    grocerySortMode: GrocerySortMode,
    transitSortMode: TransitSortMode = TransitSortMode.DATE,
    prescriptionSortMode: PrescriptionSortMode = PrescriptionSortMode.YEAR,
    prescriptionSubFilter: PrescriptionSubFilter = PrescriptionSubFilter.ALL,
    warrantySortMode: WarrantySortMode = WarrantySortMode.EXPIRY,
    miscSortMode: MiscSortMode = MiscSortMode.DATE,
    selectedMiscCategory: String? = null,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ReceiptFilter) -> Unit,
    onGasSortChange: (GasSortMode) -> Unit,
    onGrocerySortChange: (GrocerySortMode) -> Unit,
    onTransitSortChange: (TransitSortMode) -> Unit = {},
    onPrescriptionSortChange: (PrescriptionSortMode) -> Unit = {},
    onPrescriptionSubFilterChange: (PrescriptionSubFilter) -> Unit = {},
    onWarrantySortChange: (WarrantySortMode) -> Unit = {},
    onMiscSortChange: (MiscSortMode) -> Unit = {},
    onSelectMiscCategory: (String?) -> Unit = {},
    onOpenScan: () -> Unit,
    onManualAdd: () -> Unit,
    onOpenReceipt: (Receipt) -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignOut: () -> Unit,
    households: List<Household> = emptyList(),
    selectedVaultId: String? = null,
    onSelectVault: (String?) -> Unit = {},
    isPreviewMode: Boolean = false,
    vaultGroups: List<VaultGroup> = emptyList(),
    selectedGroupId: String? = null,
    onSelectGroupId: (String?) -> Unit = {},
    filterAndSort: (
        List<Receipt>,
        ReceiptFilter,
        String,
        GasSortMode,
        GrocerySortMode,
        String?,
        TransitSortMode,
        PrescriptionSortMode,
        PrescriptionSubFilter,
        WarrantySortMode,
        MiscSortMode,
        String?
    ) -> List<Receipt>,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val activeHousehold = remember(households, selectedVaultId) {
        selectedVaultId?.let { id -> households.firstOrNull { it.id == id } }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        when (uiState) {
            is LedgerUiState.Loading -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Syncing your receipt ledger…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            is LedgerUiState.Error -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.widthIn(max = 420.dp)) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Couldn't load receipts", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(uiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            is LedgerUiState.Success -> {
                val allReceipts = uiState.receipts
                val activeGroupFilter = if (activeHousehold == null) selectedGroupId else null
                val miscCategoryCounts = remember(allReceipts, activeGroupFilter) {
                    allReceipts
                        .filter { r ->
                            (activeGroupFilter.isNullOrBlank() || activeGroupFilter in r.groupIds) &&
                                r.parsedType == ReceiptType.MISC &&
                                r.customCategory.isNotBlank()
                        }
                        .groupBy { it.customCategory.trim().lowercase() }
                        .values
                        .map { group -> group.first().customCategory.trim() to group.size }
                        .sortedBy { it.first.lowercase() }
                }
                val effectiveMiscCategoryFilter = selectedMiscCategory?.takeIf { sel ->
                    miscCategoryCounts.any { it.first.equals(sel, ignoreCase = true) }
                }
                val filtered = remember(
                    allReceipts,
                    selectedFilter,
                    searchQuery,
                    gasSortMode,
                    grocerySortMode,
                    transitSortMode,
                    prescriptionSortMode,
                    prescriptionSubFilter,
                    warrantySortMode,
                    miscSortMode,
                    effectiveMiscCategoryFilter,
                    activeGroupFilter
                ) {
                    filterAndSort(
                        allReceipts,
                        selectedFilter,
                        searchQuery,
                        gasSortMode,
                        grocerySortMode,
                        activeGroupFilter,
                        transitSortMode,
                        prescriptionSortMode,
                        prescriptionSubFilter,
                        warrantySortMode,
                        miscSortMode,
                        effectiveMiscCategoryFilter
                    )
                }
                val totalSpend = remember(allReceipts) { allReceipts.sumOf { it.total } }
                val gasSpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.GAS }.sumOf { it.total } }
                val grocerySpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.GROCERY }.sumOf { it.total } }
                val transitSpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.TRANSIT }.sumOf { it.total } }
                val rxSpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.PRESCRIPTION }.sumOf { it.total } }
                val warrantySpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.WARRANTY }.sumOf { it.total } }
                val miscSpend = remember(allReceipts) { allReceipts.filter { it.parsedType == ReceiptType.MISC }.sumOf { it.total } }

                val rxSubCounts = remember(allReceipts, activeGroupFilter) {
                    val scopedRx = allReceipts.filter { r ->
                        (activeGroupFilter.isNullOrBlank() || activeGroupFilter in r.groupIds) &&
                            r.parsedType == ReceiptType.PRESCRIPTION
                    }
                    val pharmacy = scopedRx.count { it.parsedPrescriptionCategory == PrescriptionCategory.PHARMACY }
                    val eyeCare = scopedRx.count { it.parsedPrescriptionCategory == PrescriptionCategory.EYE_CARE }
                    Triple(scopedRx.size, pharmacy, eyeCare)
                }

                val rxYearTotals = remember(filtered, selectedFilter) {
                    if (selectedFilter != ReceiptFilter.PRESCRIPTION) emptyList()
                    else filtered
                        .groupBy { it.yearString.ifBlank { "Unknown" } }
                        .entries
                        .sortedByDescending { it.key }
                        .map { (year, list) -> Triple(year, list.sumOf { it.total }, list.size) }
                }

                val warrantySummary = remember(filtered, selectedFilter) {
                    if (selectedFilter != ReceiptFilter.WARRANTY) null
                    else {
                        val statuses = filtered.map { evaluateWarrantyStatus(it) }
                        WarrantySummaryStats(
                            active = statuses.count { it == WarrantyStatus.ACTIVE },
                            expiringSoon = statuses.count { it == WarrantyStatus.EXPIRING_SOON },
                            lifetime = statuses.count { it == WarrantyStatus.LIFETIME },
                            expired = statuses.count { it == WarrantyStatus.EXPIRED },
                            totalProtectedValue = filtered.sumOf { it.total }
                        )
                    }
                }

                // Compute optional group label for Gas/Grocery/Transit/Prescription/Misc sorting modes
                val groupedSections: List<Pair<String, List<Receipt>>>? = remember(
                    filtered,
                    selectedFilter,
                    gasSortMode,
                    grocerySortMode,
                    transitSortMode,
                    prescriptionSortMode,
                    prescriptionSubFilter,
                    warrantySortMode,
                    miscSortMode
                ) {
                    when {
                        selectedFilter == ReceiptFilter.GAS && gasSortMode in listOf(GasSortMode.REGION, GasSortMode.PROVINCE_STATE, GasSortMode.COUNTRY) -> {
                            filtered.groupBy { r ->
                                when (gasSortMode) {
                                    GasSortMode.REGION -> r.region.ifBlank { "No Region Set" }
                                    GasSortMode.PROVINCE_STATE -> r.provinceState.ifBlank { "No Province/State" }
                                    GasSortMode.COUNTRY -> r.country.ifBlank { "No Country Set" }
                                    else -> ""
                                }
                            }.entries.toList().map { it.key to it.value }
                        }
                        selectedFilter == ReceiptFilter.GROCERY && grocerySortMode != GrocerySortMode.DATE -> {
                            filtered.groupBy { r ->
                                when (grocerySortMode) {
                                    GrocerySortMode.YEAR -> r.yearString.ifBlank { "Unknown Year" }
                                    GrocerySortMode.MONTH -> formatMonthYearLabel(r.yearMonthString).ifBlank { "Unknown Month" }
                                    GrocerySortMode.SEASON -> r.season.label
                                    GrocerySortMode.STORE -> r.merchantName.ifBlank { "Unknown Store" }
                                    GrocerySortMode.REGION -> r.region.ifBlank { "No Region Set" }
                                    GrocerySortMode.BUYER -> if (r.buyerInitials.isNotBlank()) "${r.buyerInitials}${if (r.buyerName.isNotBlank()) " — ${r.buyerName}" else ""}" else "Unassigned"
                                    else -> ""
                                }
                            }.entries.toList().map { it.key to it.value }
                        }
                        selectedFilter == ReceiptFilter.TRANSIT && transitSortMode != TransitSortMode.DATE -> {
                            filtered.groupBy { r ->
                                when (transitSortMode) {
                                    TransitSortMode.OPERATOR -> r.merchantName.ifBlank { "Unknown Provider" }
                                    TransitSortMode.REGION -> r.region.ifBlank { "No Region Set" }
                                    TransitSortMode.BUYER -> if (r.buyerInitials.isNotBlank()) "${r.buyerInitials}${if (r.buyerName.isNotBlank()) " — ${r.buyerName}" else ""}" else "Unassigned"
                                    else -> ""
                                }
                            }.entries.toList().map { it.key to it.value }
                        }
                        selectedFilter == ReceiptFilter.PRESCRIPTION && prescriptionSortMode != PrescriptionSortMode.DATE -> {
                            filtered.groupBy { r ->
                                when (prescriptionSortMode) {
                                    PrescriptionSortMode.YEAR -> "Tax Year ${r.yearString.ifBlank { "Unknown" }}"
                                    PrescriptionSortMode.PHARMACY -> r.merchantName.ifBlank {
                                        if (prescriptionSubFilter == PrescriptionSubFilter.EYE_CARE) "Unknown Provider" else "Unknown Pharmacy"
                                    }
                                    PrescriptionSortMode.BUYER -> if (r.buyerInitials.isNotBlank()) "${r.buyerInitials}${if (r.buyerName.isNotBlank()) " — ${r.buyerName}" else ""}" else "Unassigned"
                                    else -> ""
                                }
                            }.entries.toList().map { it.key to it.value }
                        }
                        selectedFilter == ReceiptFilter.WARRANTY && warrantySortMode == WarrantySortMode.BUYER -> {
                            filtered.groupBy { r ->
                                if (r.buyerInitials.isNotBlank()) "${r.buyerInitials}${if (r.buyerName.isNotBlank()) " — ${r.buyerName}" else ""}" else "Unassigned"
                            }.entries.toList().map { it.key to it.value }
                        }
                        selectedFilter == ReceiptFilter.MISC && miscSortMode != MiscSortMode.DATE -> {
                            filtered.groupBy { r ->
                                when (miscSortMode) {
                                    MiscSortMode.CATEGORY -> r.customCategory.trim().ifBlank { "Uncategorized" }
                                    MiscSortMode.YEAR -> r.yearString.ifBlank { "Unknown Year" }
                                    MiscSortMode.MERCHANT -> r.merchantName.ifBlank { "Unknown Merchant" }
                                    MiscSortMode.BUYER -> if (r.buyerInitials.isNotBlank()) "${r.buyerInitials}${if (r.buyerName.isNotBlank()) " — ${r.buyerName}" else ""}" else "Unassigned"
                                    else -> ""
                                }
                            }.entries.toList().map { it.key to it.value }
                        }
                        else -> null
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header
                    item(key = "header") {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(shape = RoundedCornerShape(12.dp), color = EmeraldPine, modifier = Modifier.size(38.dp)) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_snapledger_fg_1797611383260),
                                        contentDescription = stringResource(R.string.cd_app_logo),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                                        if (activeHousehold != null) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier
                                                    .clickable(onClick = onOpenHousehold)
                                                    .testTag("ledger_shared_badge")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Groups,
                                                        contentDescription = "Shared household",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Shared",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    val sub = if (activeHousehold != null) {
                                        "${allReceipts.size} stored • ${activeHousehold.name}"
                                    } else {
                                        "${allReceipts.size} stored • Personal Vault"
                                    }
                                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Box {
                                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.testTag("account_menu_button")) {
                                    Icon(Icons.Rounded.AccountCircle, contentDescription = stringResource(R.string.cd_account_menu), modifier = Modifier.size(28.dp))
                                }
                                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                    if (!userEmail.isNullOrBlank()) {
                                        DropdownMenuItem(text = { Text(userEmail, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }, onClick = {}, enabled = false)
                                    }
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null) }, text = { Text("Vaults & Households") }, onClick = { menuExpanded = false; onOpenHousehold() })
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) }, text = { Text("Settings & About") }, onClick = { menuExpanded = false; onOpenAbout() })
                                    DropdownMenuItem(leadingIcon = { Icon(Icons.Rounded.Logout, contentDescription = null) }, text = { Text(if (userEmail == "Preview Mode") "Sign in with Google" else "Sign out") }, onClick = { menuExpanded = false; onSignOut() })
                                }
                            }
                        }
                    }

                    // Direct Vault Switcher on Main Ledger
                    if (!isPreviewMode) {
                        item(key = "vault_switcher") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = activeHousehold == null,
                                    onClick = { onSelectVault(null) },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Personal Vault", maxLines = 1) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("ledger_vault_chip_personal")
                                )
                                households.forEach { hh ->
                                    FilterChip(
                                        selected = activeHousehold?.id == hh.id,
                                        onClick = { onSelectVault(hh.id) },
                                        leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(hh.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("ledger_vault_chip_${hh.id}")
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = onOpenHousehold,
                                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(if (households.isEmpty()) "Add Household" else "Manage", maxLines = 1) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("ledger_vault_manage_chip")
                                )
                            }
                        }
                    }

                    // Summary Card
                    item(key = "summary") { SpendSummaryCard(totalSpend, gasSpend, grocerySpend, transitSpend, rxSpend, warrantySpend, miscSpend, allReceipts.size) }

                    // Search, Category Filter & Dynamic Sort Bar
                    if (allReceipts.isNotEmpty() || searchQuery.isNotBlank()) {
                        item(key = "controls") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchChange,
                                    placeholder = { Text("Search store, pharmacy, category, car, or item…", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { onSearchChange("") }) {
                                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("ledger_search_input")
                                )

                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Row(
                                        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ReceiptFilter.entries.forEach { filter ->
                                            FilterChip(
                                                selected = selectedFilter == filter,
                                                onClick = { onFilterChange(filter) },
                                                label = { Text(filter.label, maxLines = 1) },
                                                leadingIcon = when (filter) {
                                                    ReceiptFilter.GAS -> { { Icon(Icons.Rounded.LocalGasStation, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.GROCERY -> { { Icon(Icons.Rounded.ShoppingBasket, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.TRANSIT -> { { Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.PRESCRIPTION -> { { Icon(Icons.Rounded.Medication, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.WARRANTY -> { { Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.MISC -> { { Icon(Icons.Rounded.Category, contentDescription = null, modifier = Modifier.size(16.dp)) } }
                                                    ReceiptFilter.ALL -> null
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                ),
                                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                                            )
                                        }
                                    }
                                    IconButton(onClick = onManualAdd, modifier = Modifier.testTag("manual_add_icon_button")) {
                                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.manual_entry), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                // Personal Sub-Group filter chips (Personal Vault mode)
                                if (activeHousehold == null && vaultGroups.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilterChip(
                                            selected = selectedGroupId == null,
                                            onClick = { onSelectGroupId(null) },
                                            label = { Text("All Personal") },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        vaultGroups.forEach { grp ->
                                            FilterChip(
                                                selected = selectedGroupId == grp.id,
                                                onClick = { onSelectGroupId(if (selectedGroupId == grp.id) null else grp.id) },
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(vaultGroupColor(grp.colorKey))
                                                    )
                                                },
                                                label = { Text(grp.name) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = vaultGroupColor(grp.colorKey).copy(alpha = 0.16f)
                                                )
                                            )
                                        }
                                    }
                                }

                                // Context-aware Sort Chips for Gas or Grocery
                                if (selectedFilter == ReceiptFilter.GAS) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = FuelAmber, modifier = Modifier.size(18.dp))
                                        GasSortMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = gasSortMode == mode,
                                                onClick = { onGasSortChange(mode) },
                                                label = { Text(mode.label) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = FuelAmberSoft,
                                                    selectedLabelColor = FuelAmber
                                                )
                                            )
                                        }
                                    }
                                } else if (selectedFilter == ReceiptFilter.GROCERY) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = GrocerySage, modifier = Modifier.size(18.dp))
                                        GrocerySortMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = grocerySortMode == mode,
                                                onClick = { onGrocerySortChange(mode) },
                                                label = { Text(mode.label) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = GrocerySageSoft,
                                                    selectedLabelColor = GrocerySage
                                                )
                                            )
                                        }
                                    }
                                } else if (selectedFilter == ReceiptFilter.TRANSIT) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = TransitBlue, modifier = Modifier.size(18.dp))
                                        TransitSortMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = transitSortMode == mode,
                                                onClick = { onTransitSortChange(mode) },
                                                label = { Text(mode.label) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = TransitBlueSoft,
                                                    selectedLabelColor = TransitBlue
                                                )
                                            )
                                        }
                                    }
                                } else if (selectedFilter == ReceiptFilter.PRESCRIPTION) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            PrescriptionSubFilter.entries.forEach { sub ->
                                                val count = when (sub) {
                                                    PrescriptionSubFilter.ALL -> rxSubCounts.first
                                                    PrescriptionSubFilter.PHARMACY -> rxSubCounts.second
                                                    PrescriptionSubFilter.EYE_CARE -> rxSubCounts.third
                                                }
                                                val activeBg = if (sub == PrescriptionSubFilter.EYE_CARE) EyeCareIndigoSoft else RxVioletSoft
                                                val activeFg = if (sub == PrescriptionSubFilter.EYE_CARE) EyeCareIndigo else RxViolet
                                                FilterChip(
                                                    selected = prescriptionSubFilter == sub,
                                                    onClick = { onPrescriptionSubFilterChange(sub) },
                                                    leadingIcon = when (sub) {
                                                        PrescriptionSubFilter.PHARMACY -> { { Icon(Icons.Rounded.Medication, contentDescription = null, modifier = Modifier.size(15.dp)) } }
                                                        PrescriptionSubFilter.EYE_CARE -> { { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp)) } }
                                                        PrescriptionSubFilter.ALL -> null
                                                    },
                                                    label = { Text("${sub.label} ($count)") },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = activeBg,
                                                        selectedLabelColor = activeFg,
                                                        selectedLeadingIconColor = activeFg
                                                    ),
                                                    modifier = Modifier.testTag("rx_sub_filter_${sub.name.lowercase()}")
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = RxViolet, modifier = Modifier.size(18.dp))
                                            PrescriptionSortMode.entries.forEach { mode ->
                                                val chipLabel = if (mode == PrescriptionSortMode.PHARMACY && prescriptionSubFilter == PrescriptionSubFilter.EYE_CARE) {
                                                    "Provider"
                                                } else {
                                                    mode.label
                                                }
                                                FilterChip(
                                                    selected = prescriptionSortMode == mode,
                                                    onClick = { onPrescriptionSortChange(mode) },
                                                    label = { Text(chipLabel) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = RxVioletSoft,
                                                        selectedLabelColor = RxViolet
                                                    )
                                                )
                                            }
                                        }
                                    }
                                } else if (selectedFilter == ReceiptFilter.WARRANTY) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = WarrantyTeal, modifier = Modifier.size(18.dp))
                                        WarrantySortMode.entries.forEach { mode ->
                                            FilterChip(
                                                selected = warrantySortMode == mode,
                                                onClick = { onWarrantySortChange(mode) },
                                                label = { Text(mode.label) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = WarrantyTealSoft,
                                                    selectedLabelColor = WarrantyTealDark
                                                ),
                                                modifier = Modifier.testTag("warranty_sort_${mode.name.lowercase()}")
                                            )
                                        }
                                    }
                                } else if (selectedFilter == ReceiptFilter.MISC) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = MiscSlate, modifier = Modifier.size(18.dp))
                                            MiscSortMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = miscSortMode == mode,
                                                    onClick = { onMiscSortChange(mode) },
                                                    label = { Text(mode.label) },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MiscSlateSoft,
                                                        selectedLabelColor = MiscSlate
                                                    )
                                                )
                                            }
                                        }
                                        if (miscCategoryCounts.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Rounded.Category, contentDescription = null, tint = MiscSlate, modifier = Modifier.size(16.dp))
                                                FilterChip(
                                                    selected = effectiveMiscCategoryFilter == null,
                                                    onClick = { onSelectMiscCategory(null) },
                                                    label = { Text("All Categories") },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MiscSlateSoft,
                                                        selectedLabelColor = MiscSlate
                                                    ),
                                                    modifier = Modifier.testTag("misc_cat_filter_all")
                                                )
                                                miscCategoryCounts.forEach { (catName, count) ->
                                                    val selected = effectiveMiscCategoryFilter?.equals(catName, ignoreCase = true) == true
                                                    FilterChip(
                                                        selected = selected,
                                                        onClick = { onSelectMiscCategory(if (selected) null else catName) },
                                                        label = { Text("$catName ($count)") },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = MiscSlateSoft,
                                                            selectedLabelColor = MiscSlate
                                                        ),
                                                        modifier = Modifier.testTag("misc_cat_filter_${catName.lowercase().replace(" ", "_")}")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Prescriptions Annual Tax Summary Card when viewing Prescriptions tab
                    if (selectedFilter == ReceiptFilter.PRESCRIPTION && rxYearTotals.isNotEmpty()) {
                        val isEyeFilter = prescriptionSubFilter == PrescriptionSubFilter.EYE_CARE
                        val rxAccent = if (isEyeFilter) EyeCareIndigo else RxViolet
                        val rxTitle = when (prescriptionSubFilter) {
                            PrescriptionSubFilter.ALL -> "Prescriptions & Eye Care Tax Totals"
                            PrescriptionSubFilter.PHARMACY -> "Pharmacy Rx Tax Totals by Year"
                            PrescriptionSubFilter.EYE_CARE -> "Eye Care Tax Totals by Year"
                        }
                        val rxCountSuffix = when (prescriptionSubFilter) {
                            PrescriptionSubFilter.ALL -> "total"
                            PrescriptionSubFilter.PHARMACY -> "Rx"
                            PrescriptionSubFilter.EYE_CARE -> "eye care"
                        }
                        item(key = "rx_tax_summary") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rx_tax_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                if (isEyeFilter) Icons.Rounded.Visibility else Icons.Rounded.Medication,
                                                contentDescription = null,
                                                tint = rxAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(rxTitle, style = MaterialTheme.typography.titleSmall, color = rxAccent)
                                        }
                                        Text(
                                            text = "${filtered.size} $rxCountSuffix",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    rxYearTotals.forEachIndexed { idx, (year, total, count) ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Tax Year $year ($count ${if (count == 1) "receipt" else "receipts"})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = formatCurrency(total),
                                                style = monoAmountStyle(14.5f, FontWeight.Bold),
                                                color = rxAccent
                                            )
                                        }
                                        if (idx < rxYearTotals.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Warranty Coverage Summary Card when viewing Warranties tab
                    if (selectedFilter == ReceiptFilter.WARRANTY && warrantySummary != null) {
                        item(key = "warranty_summary") {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("warranty_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = WarrantyTeal, modifier = Modifier.size(18.dp))
                                            Text("Warranty Coverage Summary", style = MaterialTheme.typography.titleSmall, color = WarrantyTeal)
                                        }
                                        Text(
                                            text = formatCurrency(warrantySummary.totalProtectedValue),
                                            style = monoAmountStyle(14.5f, FontWeight.Bold),
                                            color = WarrantyTealDark
                                        )
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        WarrantyCountPill("Active", warrantySummary.active, WarrantyTealSoft, WarrantyTealDark)
                                        WarrantyCountPill("Expiring ≤60d", warrantySummary.expiringSoon, FuelAmberSoft, FuelAmber)
                                        WarrantyCountPill("Lifetime", warrantySummary.lifetime, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                        WarrantyCountPill("Expired", warrantySummary.expired, MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    // Content
                    if (allReceipts.isEmpty()) {
                        item(key = "empty_all") {
                            EmptyLedgerCard(stringResource(R.string.empty_title), stringResource(R.string.empty_subtitle), true, onOpenScan, onManualAdd)
                        }
                    } else if (filtered.isEmpty()) {
                        item(key = "empty_filtered") {
                            EmptyLedgerCard(stringResource(R.string.empty_filter_title), stringResource(R.string.empty_filter_subtitle), false, onOpenScan, onManualAdd)
                        }
                    } else if (groupedSections != null) {
                        groupedSections.forEach { (groupTitle, groupItems) ->
                            val groupTotal = groupItems.sumOf { it.total }
                            item(key = "grp_$groupTitle") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$groupTitle (${groupItems.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = formatCurrency(groupTotal),
                                        style = monoAmountStyle(13.5f, FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(items = groupItems, key = { it.id }) { receipt ->
                                ReceiptCardRow(receipt = receipt, onClick = { onOpenReceipt(receipt) })
                            }
                        }
                    } else {
                        item(key = "list_label") {
                            Text(
                                text = "Receipts (${filtered.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                            )
                        }
                        items(items = filtered, key = { it.id }) { receipt ->
                            AnimatedVisibility(visible = true, enter = fadeIn(animationSpec = spring())) {
                                ReceiptCardRow(receipt = receipt, onClick = { onOpenReceipt(receipt) })
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class WarrantySummaryStats(
    val active: Int,
    val expiringSoon: Int,
    val lifetime: Int,
    val expired: Int,
    val totalProtectedValue: Double
)

@Composable
private fun WarrantyCountPill(label: String, count: Int, bgColor: Color, fgColor: Color) {
    Surface(shape = RoundedCornerShape(10.dp), color = bgColor) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(count.toString(), style = monoAmountStyle(13f, FontWeight.Bold), color = fgColor)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fgColor)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpendSummaryCard(
    totalSpend: Double,
    gasSpend: Double,
    grocerySpend: Double,
    transitSpend: Double,
    rxSpend: Double,
    warrantySpend: Double,
    miscSpend: Double,
    receiptCount: Int
) {
    val gasFraction = if (totalSpend > 0.0) (gasSpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f
    val groceryFraction = if (totalSpend > 0.0) (grocerySpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f
    val transitFraction = if (totalSpend > 0.0) (transitSpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f
    val rxFraction = if (totalSpend > 0.0) (rxSpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f
    val warrantyFraction = if (totalSpend > 0.0) (warrantySpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f
    val miscFraction = if (totalSpend > 0.0) (miscSpend / totalSpend).toFloat().coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(EmeraldPine, EmeraldPineDeep)))
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text("TOTAL TRACKED SPEND", style = MaterialTheme.typography.labelSmall, color = EmeraldBright.copy(alpha = 0.85f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formatCurrency(totalSpend), style = monoAmountStyle(30f, FontWeight.Bold), color = Color.White)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.12f)) {
                    Text("$receiptCount saved", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (gasFraction > 0f) Box(modifier = Modifier.weight(gasFraction).fillMaxHeight().background(FuelAmber))
                    if (groceryFraction > 0f) Box(modifier = Modifier.weight(groceryFraction).fillMaxHeight().background(EmeraldBright))
                    if (transitFraction > 0f) Box(modifier = Modifier.weight(transitFraction).fillMaxHeight().background(TransitBlue))
                    if (rxFraction > 0f) Box(modifier = Modifier.weight(rxFraction).fillMaxHeight().background(RxViolet))
                    if (warrantyFraction > 0f) Box(modifier = Modifier.weight(warrantyFraction).fillMaxHeight().background(WarrantyTealSoft))
                    if (miscFraction > 0f) Box(modifier = Modifier.weight(miscFraction).fillMaxHeight().background(MiscSlateSoft))
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SpendLegendStat(dotColor = FuelAmber, label = "Gas", amount = gasSpend)
                SpendLegendStat(dotColor = EmeraldBright, label = "Groceries", amount = grocerySpend)
                SpendLegendStat(dotColor = TransitBlue, label = "Transit", amount = transitSpend)
                SpendLegendStat(dotColor = RxViolet, label = "Rx / Eye", amount = rxSpend)
                if (warrantySpend > 0.0) {
                    SpendLegendStat(dotColor = WarrantyTealSoft, label = "Warranties", amount = warrantySpend)
                }
                SpendLegendStat(dotColor = MiscSlateSoft, label = "Misc", amount = miscSpend)
            }
        }
    }
}

@Composable
private fun SpendLegendStat(dotColor: Color, label: String, amount: Double) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Text(label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f), maxLines = 1)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(formatCurrency(amount), style = monoAmountStyle(14f, FontWeight.SemiBold), color = Color.White, maxLines = 1)
    }
}

@Composable
private fun ReceiptCardRow(receipt: Receipt, onClick: () -> Unit) {
    val isGas = receipt.parsedType == ReceiptType.GAS
    val isTransit = receipt.parsedType == ReceiptType.TRANSIT
    val isRx = receipt.parsedType == ReceiptType.PRESCRIPTION
    val isEyeCare = isRx && receipt.isEyeCare
    val isWarranty = receipt.parsedType == ReceiptType.WARRANTY
    val isMisc = receipt.parsedType == ReceiptType.MISC
    val warrantyStatus = remember(receipt) { if (isWarranty) evaluateWarrantyStatus(receipt) else null }

    val badgeBg = when {
        isEyeCare -> EyeCareIndigoSoft
        else -> when (receipt.parsedType) {
            ReceiptType.GAS -> FuelAmberSoft
            ReceiptType.GROCERY -> GrocerySageSoft
            ReceiptType.TRANSIT -> TransitBlueSoft
            ReceiptType.PRESCRIPTION -> RxVioletSoft
            ReceiptType.WARRANTY -> WarrantyTealSoft
            ReceiptType.MISC -> MiscSlateSoft
        }
    }
    val badgeTint = when {
        isEyeCare -> EyeCareIndigo
        else -> when (receipt.parsedType) {
            ReceiptType.GAS -> FuelAmber
            ReceiptType.GROCERY -> GrocerySage
            ReceiptType.TRANSIT -> TransitBlue
            ReceiptType.PRESCRIPTION -> RxViolet
            ReceiptType.WARRANTY -> WarrantyTeal
            ReceiptType.MISC -> MiscSlate
        }
    }
    val icon = when {
        isEyeCare -> Icons.Rounded.Visibility
        else -> when (receipt.parsedType) {
            ReceiptType.GAS -> Icons.Rounded.LocalGasStation
            ReceiptType.GROCERY -> Icons.Rounded.ShoppingBasket
            ReceiptType.TRANSIT -> Icons.Rounded.DirectionsTransit
            ReceiptType.PRESCRIPTION -> Icons.Rounded.Medication
            ReceiptType.WARRANTY -> Icons.Rounded.Shield
            ReceiptType.MISC -> Icons.Rounded.Category
        }
    }
    val typeBadgeLabel = when {
        isEyeCare -> "Eye Care"
        isMisc && receipt.customCategory.isNotBlank() -> receipt.customCategory.trim()
        else -> receipt.parsedType.displayLabel
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("receipt_item_card_${receipt.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(badgeBg), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = typeBadgeLabel, tint = badgeTint, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val primaryTitle = if (isWarranty && receipt.warrantyProduct.isNotBlank()) {
                        receipt.warrantyProduct
                    } else {
                        receipt.merchantName.ifBlank { "Untitled Receipt" }
                    }
                    Text(
                        text = primaryTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (receipt.buyerInitials.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                text = receipt.buyerInitials,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (receipt.hasImage) {
                        val photoCount = receipt.effectiveImageCount
                        if (photoCount > 1) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(Icons.Rounded.Image, contentDescription = "$photoCount saved photos", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(11.dp))
                                    Text(
                                        text = "$photoCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        } else {
                            Icon(Icons.Rounded.Image, contentDescription = "Has saved receipt photo", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                        }
                    }
                    if (receipt.parsedSource == ReceiptSource.AI_SCAN) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Scanned", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                    }
                }

                val metaText = when {
                    isGas -> buildList {
                        add(formatDisplayDate(receipt.purchaseDate))
                        if (receipt.effectiveFuelVolume > 0.0) add(formatFuelVolume(receipt.effectiveFuelVolume, receipt.parsedFuelUnit))
                        if (receipt.odometer > 0.0) add("${formatDistance(receipt.odometer, receipt.parsedDistanceUnit)} odo")
                        if (receipt.distanceTraveled > 0.0) add("${formatDistance(receipt.distanceTraveled, receipt.parsedDistanceUnit)} trip")
                    }.joinToString(" • ")
                    isWarranty -> buildList {
                        if (receipt.merchantName.isNotBlank() && receipt.warrantyProduct.isNotBlank()) add(receipt.merchantName)
                        add(formatDisplayDate(receipt.purchaseDate))
                        val term = formatWarrantyTerm(receipt.warrantyMonths, receipt.warrantyLifetime)
                        if (term.isNotBlank()) add(term)
                    }.joinToString(" • ")
                    else -> buildList {
                        add(formatDisplayDate(receipt.purchaseDate))
                        val count = receipt.lineItems.size
                        if (count > 0) add("$count ${if (count == 1) "item" else "items"}")
                        if (receipt.cardLast4.isNotBlank()) add("••${receipt.cardLast4}")
                        else if (receipt.paymentMethod.isNotBlank()) add(receipt.paymentMethod)
                    }.joinToString(" • ")
                }
                Text(metaText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)

                if (isWarranty && warrantyStatus != null) {
                    val (statusBg, statusFg) = when (warrantyStatus) {
                        WarrantyStatus.ACTIVE -> WarrantyTealSoft to WarrantyTealDark
                        WarrantyStatus.EXPIRING_SOON -> FuelAmberSoft to FuelAmber
                        WarrantyStatus.LIFETIME -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                        WarrantyStatus.EXPIRED -> MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val expiryDetail = when {
                        receipt.warrantyLifetime -> "Lifetime coverage"
                        receipt.warrantyExpiryDate.isNotBlank() -> {
                            val days = daysUntilWarrantyExpiry(receipt.warrantyExpiryDate)
                            val dateText = "Exp ${formatDisplayDate(receipt.warrantyExpiryDate)}"
                            if (days != null && days in 0..60) "$dateText (${days}d left)" else dateText
                        }
                        else -> ""
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                            Text(
                                text = warrantyStatus.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusFg,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        val extra = buildList {
                            if (expiryDetail.isNotBlank()) add(expiryDetail)
                            if (receipt.warrantySerial.isNotBlank()) add("S/N ${receipt.warrantySerial}")
                        }.joinToString(" • ")
                        if (extra.isNotBlank()) {
                            Text(extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    val subTag = buildList {
                        if (isGas && receipt.vehicleName.isNotBlank()) add(receipt.vehicleName)
                        if (isMisc && receipt.customCategory.isNotBlank()) add(receipt.customCategory.trim())
                        if (isRx && receipt.yearString.isNotBlank()) add("Tax ${receipt.yearString}")
                        if ((isTransit || isRx || isMisc) && receipt.notes.isNotBlank()) add(receipt.notes.lineSequence().first().take(48))
                        if (receipt.locationSummary.isNotBlank()) add(receipt.locationSummary)
                        if (!isGas && !isRx) add(receipt.season.label)
                    }.joinToString(" • ")
                    if (subTag.isNotBlank()) {
                        Text(subTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(formatCurrency(receipt.total), style = monoAmountStyle(15.5f, FontWeight.Bold))
                if (isGas && receipt.effectivePricePerUnit > 0.0) {
                    Text(formatFuelPrice(receipt.effectivePricePerUnit, receipt.parsedFuelUnit), style = MaterialTheme.typography.labelSmall, color = badgeTint)
                } else {
                    Text(
                        text = typeBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLedgerCard(title: String, subtitle: String, showArtwork: Boolean, onScan: () -> Unit, onManualAdd: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (showArtwork) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_receipts_1797611388882),
                    contentDescription = stringResource(R.string.cd_empty_receipts),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 210.dp, height = 156.dp).clip(RoundedCornerShape(18.dp))
                )
                Spacer(modifier = Modifier.height(18.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (showArtwork) {
                Spacer(modifier = Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onManualAdd, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp).testTag("empty_manual_add_button")) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Manual")
                    }
                    Button(onClick = onScan, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary), modifier = Modifier.weight(1f).height(48.dp).testTag("empty_scan_button")) {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Scan OCR")
                    }
                }
            }
        }
    }
}
