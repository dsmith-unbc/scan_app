package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CardProfile
import com.example.data.DistanceUnit
import com.example.data.FUEL_GRADES
import com.example.data.FuelUnit
import com.example.data.GROCERY_CATEGORIES
import com.example.data.Household
import com.example.data.KM_PER_MILE
import com.example.data.MAX_RECEIPT_PHOTOS
import com.example.data.PrescriptionCategory
import com.example.data.Receipt
import com.example.data.ReceiptLineItem
import com.example.data.ReceiptSource
import com.example.data.ReceiptType
import com.example.data.SaveDestination
import com.example.data.TARGET_GROUP_PREFIX
import com.example.data.TARGET_HOUSEHOLD_PREFIX
import com.example.data.TARGET_PERSONAL
import com.example.data.VaultGroup
import com.example.data.Vehicle
import com.example.data.WARRANTY_DURATION_PRESETS
import com.example.data.WarrantyStatus
import com.example.data.computeWarrantyExpiryDate
import com.example.data.daysUntilWarrantyExpiry
import com.example.data.evaluateWarrantyStatus
import com.example.data.findNextOdometerReceipt
import com.example.data.findPreviousOdometerReceipt
import com.example.data.formatCurrency
import com.example.data.formatDisplayDate
import com.example.data.formatDistance
import com.example.data.formatWarrantyTerm
import com.example.data.groupTargetToken
import com.example.data.householdTargetToken
import com.example.data.parseGroupIdFromToken
import com.example.data.resolveSaveDestination
import com.example.data.roundCurrency
import com.example.data.sanitizeCardLast4
import com.example.data.sanitizeIsoDate
import com.example.data.sanitizeOptionalIsoDate
import com.example.data.todayIsoDate
import com.example.export.ExcelExporter
import com.example.ui.components.FullScreenReceiptPhotoDialog
import com.example.ui.components.ReceiptPhotoCard
import com.example.ui.components.vaultGroupColor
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReceiptEditorScreen(
    initialReceipt: Receipt,
    isNew: Boolean,
    isSaving: Boolean,
    vehicles: List<Vehicle>,
    cardProfiles: List<CardProfile>,
    allReceipts: List<Receipt> = emptyList(),
    households: List<Household> = emptyList(),
    activeHouseholdId: String? = null,
    vaultGroups: List<VaultGroup> = emptyList(),
    defaultTargetsProvider: (ReceiptType) -> Set<String> = { setOf(TARGET_PERSONAL) },
    onFindLinkedVaultTokens: suspend (Receipt) -> Set<String> = { emptySet() },
    initialImageBytes: ByteArray? = null,
    onLoadStoredImages: suspend (String, Int) -> List<ByteArray> = { _, _ -> emptyList() },
    onCompressPickedImage: (Uri, (ByteArray?) -> Unit) -> Unit = { _, cb -> cb(null) },
    onScanExtraPhoto: (Uri, (Result<Receipt>) -> Unit) -> Unit = { _, cb ->
        cb(Result.failure(IllegalStateException("AI scanning unavailable.")))
    },
    hasCustomApiKey: Boolean = false,
    onQuickSaveCard: (CardProfile) -> Unit,
    onSave: (Receipt, List<ByteArray>, Boolean, SaveDestination, Set<String?>) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val photos = remember(initialReceipt) {
        mutableStateListOf<ByteArray>().apply {
            if (initialImageBytes != null) add(initialImageBytes)
        }
    }
    var photosModified by remember(initialReceipt) { mutableStateOf(isNew && initialImageBytes != null) }
    var isLoadingImage by remember(initialReceipt) { mutableStateOf(false) }
    var showFullPhoto by remember { mutableStateOf(false) }
    var fullPhotoInitialIndex by remember { mutableIntStateOf(0) }
    var pendingReplaceIndex by remember { mutableStateOf<Int?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingExtraPhotoChoice by remember { mutableStateOf<Pair<Uri, ByteArray>?>(null) }
    var isScanningExtraPhoto by remember { mutableStateOf(false) }
    var pendingExtraScanResult by remember { mutableStateOf<Receipt?>(null) }

    LaunchedEffect(initialReceipt.id, initialReceipt.effectiveImageCount) {
        if (photos.isEmpty() && !photosModified && initialReceipt.effectiveImageCount > 0 && initialReceipt.id.isNotBlank()) {
            isLoadingImage = true
            val loaded = onLoadStoredImages(initialReceipt.id, initialReceipt.effectiveImageCount)
            if (!photosModified && photos.isEmpty()) {
                photos.addAll(loaded.take(MAX_RECEIPT_PHOTOS))
            }
            isLoadingImage = false
        }
    }

    fun handlePickedOrCapturedUri(uri: Uri) {
        val replaceIdx = pendingReplaceIndex
        pendingReplaceIndex = null
        isLoadingImage = true
        onCompressPickedImage(uri) { compressed ->
            isLoadingImage = false
            if (compressed == null) return@onCompressPickedImage
            if (replaceIdx != null && replaceIdx in photos.indices) {
                photos[replaceIdx] = compressed
                photosModified = true
            } else if (photos.isEmpty()) {
                photos.add(compressed)
                photosModified = true
            } else if (photos.size < MAX_RECEIPT_PHOTOS) {
                photos.add(compressed)
                photosModified = true
                pendingExtraPhotoChoice = uri to compressed
            } else {
                onMessage("Maximum of $MAX_RECEIPT_PHOTOS photos reached.")
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            handlePickedOrCapturedUri(uri)
        } else {
            pendingReplaceIndex = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handlePickedOrCapturedUri(uri)
        } else {
            pendingReplaceIndex = null
        }
    }

    fun launchCamera(replaceIndex: Int?) {
        pendingReplaceIndex = replaceIndex
        val uri = runCatching { createTempReceiptUri(context) }.getOrElse {
            pendingReplaceIndex = null
            onMessage("Could not prepare camera file.")
            return
        }
        pendingCameraUri = uri
        runCatching { cameraLauncher.launch(uri) }.onFailure {
            pendingCameraUri = null
            pendingReplaceIndex = null
            onMessage("No camera app available on this device.")
        }
    }

    fun launchGallery(replaceIndex: Int?) {
        pendingReplaceIndex = replaceIndex
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    var receiptType by remember(initialReceipt) { mutableStateOf(initialReceipt.parsedType) }
    val validHouseholdIds = remember(households) { households.map { it.id }.toSet() }
    val isViewingShared = activeHouseholdId != null && activeHouseholdId in validHouseholdIds
    val hasHouseholds = households.isNotEmpty()
    val currentScopeToken = remember(activeHouseholdId, isViewingShared) {
        if (isViewingShared && activeHouseholdId != null) householdTargetToken(activeHouseholdId) else TARGET_PERSONAL
    }
    var linkedVaultTokens by remember(initialReceipt.id) { mutableStateOf(setOf(currentScopeToken)) }
    LaunchedEffect(initialReceipt.id, isNew) {
        if (!isNew && initialReceipt.id.isNotBlank()) {
            val found = onFindLinkedVaultTokens(initialReceipt)
            linkedVaultTokens = if (found.isNotEmpty()) found else setOf(currentScopeToken)
        }
    }
    var selectedDestinations by remember(initialReceipt) {
        mutableStateOf(
            if (isNew) {
                defaultTargetsProvider(initialReceipt.parsedType)
            } else if (!isViewingShared) {
                buildSet {
                    add(TARGET_PERSONAL)
                    initialReceipt.groupIds.forEach { gid ->
                        if (vaultGroups.any { it.id == gid }) add(groupTargetToken(gid))
                    }
                }
            } else {
                setOf(householdTargetToken(activeHouseholdId!!))
            }
        )
    }
    var destinationsManuallyChanged by remember(initialReceipt) { mutableStateOf(false) }
    var additionalCopyTargetScopes by remember(initialReceipt.id) { mutableStateOf<Set<String?>>(emptySet()) }
    var merchantName by remember(initialReceipt) { mutableStateOf(initialReceipt.merchantName) }
    var purchaseDate by remember(initialReceipt) { mutableStateOf(sanitizeIsoDate(initialReceipt.purchaseDate)) }
    var subtotalText by remember(initialReceipt) {
        mutableStateOf(if (initialReceipt.subtotal > 0.0) formatPlainDecimal(initialReceipt.subtotal) else "")
    }
    var taxText by remember(initialReceipt) {
        mutableStateOf(if (initialReceipt.tax > 0.0) formatPlainDecimal(initialReceipt.tax) else "")
    }
    var totalText by remember(initialReceipt) {
        mutableStateOf(if (initialReceipt.total > 0.0) formatPlainDecimal(initialReceipt.total) else "")
    }
    var paymentMethod by remember(initialReceipt) { mutableStateOf(initialReceipt.paymentMethod) }
    var cardLast4 by remember(initialReceipt) { mutableStateOf(initialReceipt.cardLast4) }
    var buyerInitials by remember(initialReceipt) { mutableStateOf(initialReceipt.buyerInitials) }
    var buyerName by remember(initialReceipt) { mutableStateOf(initialReceipt.buyerName) }
    var autoMatchedCard by remember(initialReceipt) {
        mutableStateOf(cardProfiles.firstOrNull { it.cardLast4 == sanitizeCardLast4(initialReceipt.cardLast4) && initialReceipt.cardLast4.isNotBlank() })
    }

    var merchantAddress by remember(initialReceipt) { mutableStateOf(initialReceipt.merchantAddress) }
    var region by remember(initialReceipt) { mutableStateOf(initialReceipt.region) }
    var provinceState by remember(initialReceipt) { mutableStateOf(initialReceipt.provinceState) }
    var country by remember(initialReceipt) { mutableStateOf(initialReceipt.country) }
    var customCategory by remember(initialReceipt) { mutableStateOf(initialReceipt.customCategory) }
    val existingMiscCategories = remember(allReceipts, initialReceipt.customCategory) {
        buildList {
            allReceipts
                .filter { it.parsedType == ReceiptType.MISC && it.customCategory.isNotBlank() }
                .forEach { add(it.customCategory.trim()) }
            if (initialReceipt.customCategory.isNotBlank()) {
                add(initialReceipt.customCategory.trim())
            }
        }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }
    var notes by remember(initialReceipt) { mutableStateOf(initialReceipt.notes) }

    // Prescription sub-category (Pharmacy vs Eye Care)
    var prescriptionCategory by remember(initialReceipt) {
        mutableStateOf(initialReceipt.parsedPrescriptionCategory)
    }

    // Warranty fields
    var warrantyLifetime by remember(initialReceipt) { mutableStateOf(initialReceipt.warrantyLifetime) }
    var warrantyProduct by remember(initialReceipt) { mutableStateOf(initialReceipt.warrantyProduct) }
    var warrantySerial by remember(initialReceipt) { mutableStateOf(initialReceipt.warrantySerial) }
    var warrantyYearsText by remember(initialReceipt) {
        mutableStateOf(
            if (!initialReceipt.warrantyLifetime && initialReceipt.warrantyMonths >= 12) {
                (initialReceipt.warrantyMonths / 12).toString()
            } else ""
        )
    }
    var warrantyMonthsText by remember(initialReceipt) {
        mutableStateOf(
            if (!initialReceipt.warrantyLifetime && (initialReceipt.warrantyMonths % 12) > 0) {
                (initialReceipt.warrantyMonths % 12).toString()
            } else ""
        )
    }
    var warrantyExpiryDate by remember(initialReceipt) {
        mutableStateOf(sanitizeOptionalIsoDate(initialReceipt.warrantyExpiryDate))
    }
    var showWarrantyExpiryPicker by remember { mutableStateOf(false) }

    // Gas fields
    var selectedVehicleId by remember(initialReceipt) { mutableStateOf(initialReceipt.vehicleId) }
    var selectedVehicleName by remember(initialReceipt) { mutableStateOf(initialReceipt.vehicleName) }
    var fuelUnit by remember(initialReceipt) { mutableStateOf(initialReceipt.parsedFuelUnit) }
    var distanceUnit by remember(initialReceipt) { mutableStateOf(initialReceipt.parsedDistanceUnit) }
    var volumeText by remember(initialReceipt) {
        val v = initialReceipt.effectiveFuelVolume
        mutableStateOf(if (v > 0.0) formatPlainDecimal(v, 3) else "")
    }
    var priceUnitText by remember(initialReceipt) {
        val p = initialReceipt.effectivePricePerUnit
        mutableStateOf(if (p > 0.0) formatPlainDecimal(p, 3) else "")
    }
    var fuelGrade by remember(initialReceipt) { mutableStateOf(initialReceipt.fuelGrade) }
    var odometerText by remember(initialReceipt) {
        mutableStateOf(
            if (initialReceipt.odometer > 0.0) formatPlainDecimal(initialReceipt.odometer, 1) else ""
        )
    }
    var distanceTraveledText by remember(initialReceipt) {
        mutableStateOf(
            if (initialReceipt.distanceTraveled > 0.0) formatPlainDecimal(initialReceipt.distanceTraveled, 1) else ""
        )
    }

    // Grocery line items
    val lineItems = remember(initialReceipt) {
        mutableStateListOf<ReceiptLineItem>().apply { addAll(initialReceipt.lineItems) }
    }

    var validationError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }

    fun applyCardLookup(digits: String) {
        cardLast4 = digits
        val matched = if (digits.length == 4) {
            cardProfiles.firstOrNull { it.cardLast4 == digits }
        } else null
        autoMatchedCard = matched
        if (matched != null) {
            buyerInitials = matched.personInitials
            buyerName = matched.personName
            if (paymentMethod.isBlank() && matched.cardLabel.isNotBlank()) {
                paymentMethod = matched.cardLabel
            }
        }
    }

    fun currentWarrantyTotalMonths(): Int {
        if (warrantyLifetime) return 0
        val yrs = warrantyYearsText.toIntOrNull()?.coerceIn(0, 100) ?: 0
        val mos = warrantyMonthsText.toIntOrNull()?.coerceIn(0, 1199) ?: 0
        return (yrs * 12 + mos).coerceIn(0, 1200)
    }

    fun buildCurrentReceipt(): Receipt {
        val subtotal = subtotalText.toDoubleOrNull()?.coerceIn(0.0, 100000.0) ?: 0.0
        val tax = taxText.toDoubleOrNull()?.coerceIn(0.0, 100000.0) ?: 0.0
        val total = totalText.toDoubleOrNull()?.coerceIn(0.0, 100000.0) ?: (subtotal + tax)
        val volume = volumeText.toDoubleOrNull()?.coerceIn(0.0, 2000.0) ?: 0.0
        val pricePerUnit = priceUnitText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
        val odometer = odometerText.toDoubleOrNull()?.coerceIn(0.0, 3_000_000.0) ?: 0.0
        val distanceTraveled = distanceTraveledText.toDoubleOrNull()?.coerceIn(0.0, 50_000.0) ?: 0.0
        val cleanDate = sanitizeIsoDate(purchaseDate)
        val totalWarrantyMonths = currentWarrantyTotalMonths()
        val resolvedWarrantyExpiry = if (receiptType == ReceiptType.WARRANTY && !warrantyLifetime) {
            sanitizeOptionalIsoDate(warrantyExpiryDate).ifBlank {
                computeWarrantyExpiryDate(cleanDate, totalWarrantyMonths)
            }
        } else ""
        return initialReceipt.copy(
            merchantName = merchantName.trim(),
            receiptType = receiptType.wireValue,
            purchaseDate = cleanDate,
            subtotal = subtotal.roundCurrency(2),
            tax = tax.roundCurrency(2),
            total = total.roundCurrency(2),
            paymentMethod = paymentMethod.trim(),
            cardLast4 = sanitizeCardLast4(cardLast4),
            buyerInitials = buyerInitials.trim().uppercase(Locale.US),
            buyerName = buyerName.trim(),
            merchantAddress = merchantAddress.trim(),
            region = region.trim(),
            provinceState = provinceState.trim(),
            country = country.trim(),
            customCategory = if (receiptType == ReceiptType.MISC) customCategory.trim().take(60) else "",
            prescriptionCategory = if (receiptType == ReceiptType.PRESCRIPTION) prescriptionCategory.wireValue else "",
            warrantyMonths = if (receiptType == ReceiptType.WARRANTY && !warrantyLifetime) totalWarrantyMonths else 0,
            warrantyLifetime = receiptType == ReceiptType.WARRANTY && warrantyLifetime,
            warrantyExpiryDate = resolvedWarrantyExpiry,
            warrantyProduct = if (receiptType == ReceiptType.WARRANTY) warrantyProduct.trim().take(120) else "",
            warrantySerial = if (receiptType == ReceiptType.WARRANTY) warrantySerial.trim().take(80) else "",
            notes = notes.trim(),
            fuelUnit = fuelUnit.wireValue,
            distanceUnit = distanceUnit.wireValue,
            fuelVolume = if (receiptType == ReceiptType.GAS) volume.roundCurrency(3) else 0.0,
            pricePerUnit = if (receiptType == ReceiptType.GAS) pricePerUnit.roundCurrency(3) else 0.0,
            gallons = if (receiptType == ReceiptType.GAS && fuelUnit == FuelUnit.GAL) volume.roundCurrency(3) else initialReceipt.gallons,
            pricePerGallon = if (receiptType == ReceiptType.GAS && fuelUnit == FuelUnit.GAL) pricePerUnit.roundCurrency(3) else initialReceipt.pricePerGallon,
            fuelGrade = if (receiptType == ReceiptType.GAS) fuelGrade.trim() else "",
            odometer = if (receiptType == ReceiptType.GAS) odometer.roundCurrency(1) else 0.0,
            distanceTraveled = if (receiptType == ReceiptType.GAS) distanceTraveled.roundCurrency(1) else 0.0,
            vehicleId = if (receiptType == ReceiptType.GAS) selectedVehicleId else "",
            vehicleName = if (receiptType == ReceiptType.GAS) selectedVehicleName else "",
            lineItems = lineItems.toList(),
            groupIds = if (!isViewingShared) {
                selectedDestinations.mapNotNull { parseGroupIdFromToken(it) }.distinct().take(20)
            } else {
                initialReceipt.groupIds
            }
        )
    }

    val hasUnsavedChanges = run {
        if (isNew) {
            initialReceipt.parsedSource == ReceiptSource.AI_SCAN ||
                photos.isNotEmpty() ||
                merchantName.isNotBlank() ||
                totalText.isNotBlank() ||
                subtotalText.isNotBlank() ||
                taxText.isNotBlank() ||
                customCategory.isNotBlank() ||
                warrantyProduct.isNotBlank() ||
                warrantySerial.isNotBlank() ||
                warrantyYearsText.isNotBlank() ||
                warrantyMonthsText.isNotBlank() ||
                warrantyLifetime ||
                notes.isNotBlank() ||
                lineItems.isNotEmpty() ||
                odometerText.isNotBlank() ||
                distanceTraveledText.isNotBlank() ||
                volumeText.isNotBlank() ||
                priceUnitText.isNotBlank() ||
                cardLast4.isNotBlank() ||
                paymentMethod.isNotBlank() ||
                selectedVehicleId.isNotBlank() ||
                receiptType != initialReceipt.parsedType ||
                prescriptionCategory != initialReceipt.parsedPrescriptionCategory ||
                sanitizeIsoDate(purchaseDate) != sanitizeIsoDate(initialReceipt.purchaseDate)
        } else {
            val current = buildCurrentReceipt()
            val initSubtotal = initialReceipt.subtotal.roundCurrency(2)
            val initTax = initialReceipt.tax.roundCurrency(2)
            val initTotal = initialReceipt.total.roundCurrency(2)
            val initType = initialReceipt.parsedType
            val initFuelUnit = initialReceipt.parsedFuelUnit
            val initDistUnit = initialReceipt.parsedDistanceUnit
            val initVol = if (initType == ReceiptType.GAS) initialReceipt.effectiveFuelVolume.roundCurrency(3) else 0.0
            val initPpu = if (initType == ReceiptType.GAS) initialReceipt.effectivePricePerUnit.roundCurrency(3) else 0.0
            val initOdo = if (initType == ReceiptType.GAS) initialReceipt.odometer.roundCurrency(1) else 0.0
            val initTrip = if (initType == ReceiptType.GAS) initialReceipt.distanceTraveled.roundCurrency(1) else 0.0
            val initRxCat = if (initType == ReceiptType.PRESCRIPTION) initialReceipt.parsedPrescriptionCategory.wireValue else ""
            val initWarrantyLifetime = initType == ReceiptType.WARRANTY && initialReceipt.warrantyLifetime
            val initWarrantyMonths = if (initType == ReceiptType.WARRANTY && !initWarrantyLifetime) initialReceipt.warrantyMonths else 0
            val initWarrantyExpiry = if (initType == ReceiptType.WARRANTY && !initWarrantyLifetime) {
                sanitizeOptionalIsoDate(initialReceipt.warrantyExpiryDate).ifBlank {
                    computeWarrantyExpiryDate(sanitizeIsoDate(initialReceipt.purchaseDate), initWarrantyMonths)
                }
            } else ""
            val initWarrantyProduct = if (initType == ReceiptType.WARRANTY) initialReceipt.warrantyProduct.trim() else ""
            val initWarrantySerial = if (initType == ReceiptType.WARRANTY) initialReceipt.warrantySerial.trim() else ""

            photosModified ||
                current.receiptType != initType.wireValue ||
                current.merchantName != initialReceipt.merchantName.trim() ||
                current.purchaseDate != sanitizeIsoDate(initialReceipt.purchaseDate) ||
                current.subtotal != initSubtotal ||
                current.tax != initTax ||
                current.total != initTotal ||
                current.paymentMethod != initialReceipt.paymentMethod.trim() ||
                current.cardLast4 != sanitizeCardLast4(initialReceipt.cardLast4) ||
                current.buyerInitials != initialReceipt.buyerInitials.trim().uppercase(Locale.US) ||
                current.buyerName != initialReceipt.buyerName.trim() ||
                current.merchantAddress != initialReceipt.merchantAddress.trim() ||
                current.region != initialReceipt.region.trim() ||
                current.provinceState != initialReceipt.provinceState.trim() ||
                current.country != initialReceipt.country.trim() ||
                current.customCategory != (if (initType == ReceiptType.MISC) initialReceipt.customCategory.trim() else "") ||
                current.prescriptionCategory != initRxCat ||
                current.warrantyLifetime != initWarrantyLifetime ||
                current.warrantyMonths != initWarrantyMonths ||
                current.warrantyExpiryDate != initWarrantyExpiry ||
                current.warrantyProduct != initWarrantyProduct ||
                current.warrantySerial != initWarrantySerial ||
                current.notes != initialReceipt.notes.trim() ||
                current.fuelUnit != initFuelUnit.wireValue ||
                current.distanceUnit != initDistUnit.wireValue ||
                current.fuelVolume != initVol ||
                current.pricePerUnit != initPpu ||
                current.fuelGrade != (if (initType == ReceiptType.GAS) initialReceipt.fuelGrade.trim() else "") ||
                current.odometer != initOdo ||
                current.distanceTraveled != initTrip ||
                current.vehicleId != (if (initType == ReceiptType.GAS) initialReceipt.vehicleId else "") ||
                current.lineItems != initialReceipt.lineItems ||
                (!isViewingShared && current.groupIds.toSet() != initialReceipt.groupIds.toSet()) ||
                additionalCopyTargetScopes.isNotEmpty()
        }
    }

    fun requestBack() {
        if (isSaving) return
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onBack()
        }
    }

    BackHandler(enabled = !isSaving, onBack = { requestBack() })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top Header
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
                        onClick = { requestBack() },
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isNew) "Review Receipt" else "Receipt Details",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (initialReceipt.parsedSource == ReceiptSource.AI_SCAN) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "AI OCR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = if (isNew) "Verify extracted fields before saving" else "Edit or export this receipt",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isNew) {
                    IconButton(
                        onClick = {
                            val current = buildCurrentReceipt()
                            scope.launch {
                                ExcelExporter.exportToShareUri(
                                    context = context,
                                    receipts = listOf(current),
                                    vehicles = vehicles,
                                    scopeLabel = current.merchantName.take(20)
                                ).onSuccess { uri ->
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = ExcelExporter.XLSX_MIME_TYPE
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Receipt Excel"))
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "Export failed")
                                }
                            }
                        },
                        modifier = Modifier.testTag("editor_share_xlsx_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Excel file")
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_receipt),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            }

            // Scrollable Form
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (validationError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Saved Receipt Photo Copies (up to 5 photos via camera or gallery)
                ReceiptPhotoCard(
                    photos = photos.toList(),
                    isLoading = isLoadingImage,
                    maxPhotos = MAX_RECEIPT_PHOTOS,
                    onTakePhoto = { replaceIdx -> launchCamera(replaceIdx) },
                    onPickFromGallery = { replaceIdx -> launchGallery(replaceIdx) },
                    onViewPhoto = { idx ->
                        if (idx in photos.indices) {
                            fullPhotoInitialIndex = idx
                            showFullPhoto = true
                        }
                    },
                    onRemovePhoto = { idx ->
                        if (idx in photos.indices) {
                            photos.removeAt(idx)
                            photosModified = true
                        }
                    }
                )

                // Category Selector (wrapping FlowRow so all 6 categories stay legible)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ReceiptType.entries.forEach { type ->
                        val (icon, activeBg, activeFg) = when (type) {
                            ReceiptType.GAS -> Triple(Icons.Rounded.LocalGasStation, FuelAmberSoft, FuelAmber)
                            ReceiptType.GROCERY -> Triple(Icons.Rounded.ShoppingBasket, GrocerySageSoft, GrocerySage)
                            ReceiptType.TRANSIT -> Triple(Icons.Rounded.DirectionsTransit, TransitBlueSoft, TransitBlue)
                            ReceiptType.PRESCRIPTION -> Triple(Icons.Rounded.Medication, RxVioletSoft, RxViolet)
                            ReceiptType.WARRANTY -> Triple(Icons.Rounded.Shield, WarrantyTealSoft, WarrantyTeal)
                            ReceiptType.MISC -> Triple(Icons.Rounded.Category, MiscSlateSoft, MiscSlate)
                        }
                        FilterChip(
                            selected = receiptType == type,
                            onClick = {
                                receiptType = type
                                if (isNew && !destinationsManuallyChanged) {
                                    selectedDestinations = defaultTargetsProvider(type)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(type.displayLabel, maxLines = 1) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeBg,
                                selectedLabelColor = activeFg,
                                selectedLeadingIconColor = activeFg
                            ),
                            modifier = Modifier.testTag("type_segment_${type.wireValue.lowercase()}")
                        )
                    }
                }

                // Prescription Type Card (Pharmacy vs Eye Care)
                if (receiptType == ReceiptType.PRESCRIPTION) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    if (prescriptionCategory == PrescriptionCategory.EYE_CARE) Icons.Rounded.Visibility else Icons.Rounded.Medication,
                                    contentDescription = null,
                                    tint = if (prescriptionCategory == PrescriptionCategory.EYE_CARE) EyeCareIndigo else RxViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Prescription Type",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (prescriptionCategory == PrescriptionCategory.EYE_CARE) EyeCareIndigo else RxViolet
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = prescriptionCategory == PrescriptionCategory.PHARMACY,
                                    onClick = { prescriptionCategory = PrescriptionCategory.PHARMACY },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Pharmacy (Rx)") },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RxVioletSoft,
                                        selectedLabelColor = RxViolet,
                                        selectedLeadingIconColor = RxViolet
                                    ),
                                    modifier = Modifier.testTag("editor_rx_cat_pharmacy")
                                )
                                FilterChip(
                                    selected = prescriptionCategory == PrescriptionCategory.EYE_CARE,
                                    onClick = { prescriptionCategory = PrescriptionCategory.EYE_CARE },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text("Eye Care (Vision)") },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EyeCareIndigoSoft,
                                        selectedLabelColor = EyeCareIndigo,
                                        selectedLeadingIconColor = EyeCareIndigo
                                    ),
                                    modifier = Modifier.testTag("editor_rx_cat_eye_care")
                                )
                            }
                            Text(
                                text = if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                                    "Use for eye doctor / optometrist exams, prescription glasses, frames, and contact lenses."
                                } else {
                                    "Use for pharmacy prescriptions, medications, and dispensing fees. Attach up to $MAX_RECEIPT_PHOTOS photos per claim."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Warranty Details Card
                if (receiptType == ReceiptType.WARRANTY) {
                    val liveMonths = currentWarrantyTotalMonths()
                    val cleanPurchase = sanitizeIsoDate(purchaseDate)
                    val effectiveExpiry = if (warrantyLifetime) "" else {
                        sanitizeOptionalIsoDate(warrantyExpiryDate).ifBlank {
                            computeWarrantyExpiryDate(cleanPurchase, liveMonths)
                        }
                    }
                    val previewStatus = evaluateWarrantyStatus(
                        Receipt(
                            receiptType = ReceiptType.WARRANTY.wireValue,
                            purchaseDate = cleanPurchase,
                            warrantyLifetime = warrantyLifetime,
                            warrantyMonths = liveMonths,
                            warrantyExpiryDate = effectiveExpiry
                        )
                    )
                    val statusColors = when (previewStatus) {
                        WarrantyStatus.ACTIVE -> WarrantyTealSoft to WarrantyTealDark
                        WarrantyStatus.EXPIRING_SOON -> FuelAmberSoft to FuelAmber
                        WarrantyStatus.EXPIRED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                        WarrantyStatus.LIFETIME -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    }
                    val daysLeft = if (!warrantyLifetime && effectiveExpiry.isNotBlank()) daysUntilWarrantyExpiry(effectiveExpiry) else null

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_warranty_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = WarrantyTeal, modifier = Modifier.size(20.dp))
                                    Text("Warranty Details", style = MaterialTheme.typography.titleSmall, color = WarrantyTeal)
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = statusColors.first) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            when (previewStatus) {
                                                WarrantyStatus.EXPIRING_SOON, WarrantyStatus.EXPIRED -> Icons.Rounded.WarningAmber
                                                else -> Icons.Rounded.VerifiedUser
                                            },
                                            contentDescription = null,
                                            tint = statusColors.second,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = previewStatus.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = statusColors.second
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = warrantyProduct,
                                onValueChange = { warrantyProduct = it.take(120) },
                                label = { Text("Product / Covered Item") },
                                placeholder = { Text("e.g. Samsung 65\" TV, Dyson Vacuum, Winter Tires") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_warranty_product_input")
                            )

                            OutlinedTextField(
                                value = warrantySerial,
                                onValueChange = { warrantySerial = it.take(80) },
                                label = { Text("Serial / Model # (optional)") },
                                placeholder = { Text("e.g. SN-482910-A / Model QN65") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_warranty_serial_input")
                            )

                            Text(
                                text = "Warranty Duration",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                WARRANTY_DURATION_PRESETS.forEach { (label, presetMonths) ->
                                    val selected = !warrantyLifetime && liveMonths == presetMonths
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            warrantyLifetime = false
                                            warrantyYearsText = (presetMonths / 12).takeIf { it > 0 }?.toString().orEmpty()
                                            warrantyMonthsText = (presetMonths % 12).takeIf { it > 0 }?.toString().orEmpty()
                                            warrantyExpiryDate = computeWarrantyExpiryDate(cleanPurchase, presetMonths)
                                        },
                                        label = { Text(label) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = WarrantyTealSoft,
                                            selectedLabelColor = WarrantyTealDark
                                        ),
                                        modifier = Modifier.testTag("editor_warranty_preset_${presetMonths}m")
                                    )
                                }
                                FilterChip(
                                    selected = warrantyLifetime,
                                    onClick = {
                                        warrantyLifetime = true
                                        warrantyYearsText = ""
                                        warrantyMonthsText = ""
                                        warrantyExpiryDate = ""
                                    },
                                    label = { Text("Lifetime") },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WarrantyTealSoft,
                                        selectedLabelColor = WarrantyTealDark
                                    ),
                                    modifier = Modifier.testTag("editor_warranty_preset_lifetime")
                                )
                            }

                            if (!warrantyLifetime) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = warrantyYearsText,
                                        onValueChange = { raw ->
                                            warrantyYearsText = raw.filter(Char::isDigit).take(2)
                                            val m = currentWarrantyTotalMonths()
                                            warrantyExpiryDate = if (m > 0) computeWarrantyExpiryDate(cleanPurchase, m) else ""
                                        },
                                        label = { Text("Years") },
                                        placeholder = { Text("0") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_warranty_years_input")
                                    )
                                    OutlinedTextField(
                                        value = warrantyMonthsText,
                                        onValueChange = { raw ->
                                            warrantyMonthsText = raw.filter(Char::isDigit).take(3)
                                            val m = currentWarrantyTotalMonths()
                                            warrantyExpiryDate = if (m > 0) computeWarrantyExpiryDate(cleanPurchase, m) else ""
                                        },
                                        label = { Text("Months") },
                                        placeholder = { Text("0") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("editor_warranty_months_input")
                                    )
                                }

                                OutlinedButton(
                                    onClick = { showWarrantyExpiryPicker = true },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("editor_warranty_expiry_button")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    val label = if (effectiveExpiry.isNotBlank()) {
                                        val suffix = when {
                                            daysLeft == null -> ""
                                            daysLeft < 0L -> " (expired ${-daysLeft}d ago)"
                                            daysLeft == 0L -> " (expires today)"
                                            else -> " (${daysLeft}d left)"
                                        }
                                        "Expires: ${formatDisplayDate(effectiveExpiry)}$suffix"
                                    } else {
                                        "Set Warranty Expiry Date"
                                    }
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            } else {
                                Text(
                                    text = "Lifetime coverage — no expiration date. Keep receipt photo(s) safe before paper fades.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Miscellaneous Custom Category Card (manual entry or pick from existing categories)
                if (receiptType == ReceiptType.MISC) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Category,
                                    contentDescription = null,
                                    tint = MiscSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Miscellaneous Category",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MiscSlate
                                )
                            }
                            OutlinedTextField(
                                value = customCategory,
                                onValueChange = { customCategory = it.take(60) },
                                label = { Text("Enter New or Select Category") },
                                placeholder = { Text("e.g. Dining, Hardware, Pets, Travel") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("editor_custom_category_input")
                            )
                            if (existingMiscCategories.isNotEmpty()) {
                                Text(
                                    text = "Existing Categories",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    existingMiscCategories.forEach { cat ->
                                        val isSelected = customCategory.trim().equals(cat, ignoreCase = true)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                customCategory = if (isSelected) "" else cat
                                            },
                                            label = { Text(cat) },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MiscSlateSoft,
                                                selectedLabelColor = MiscSlate
                                            ),
                                            modifier = Modifier.testTag("editor_misc_cat_${cat.lowercase().replace(" ", "_")}")
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Type a category above and save — it will appear here as a quick-pick chip next time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Save To Destinations, Auto-Sync & Personal Sub-Groups
                if (hasHouseholds || vaultGroups.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Sync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isNew) "Save To (select one or more)" else "Vault Sync & Groups",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            if (isNew) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    households.forEach { hh ->
                                        val hhToken = householdTargetToken(hh.id)
                                        FilterChip(
                                            selected = hhToken in selectedDestinations,
                                            onClick = {
                                                destinationsManuallyChanged = true
                                                val next = selectedDestinations.toMutableSet()
                                                if (hhToken in next) {
                                                    val hasAnotherVault = (TARGET_PERSONAL in next) ||
                                                        next.any { it.startsWith(TARGET_HOUSEHOLD_PREFIX) && it != hhToken }
                                                    if (hasAnotherVault) next.remove(hhToken)
                                                } else {
                                                    next.add(hhToken)
                                                }
                                                selectedDestinations = next
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            label = { Text(hh.name.ifBlank { "Shared Household" }) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("editor_dest_hh_${hh.id}_chip")
                                        )
                                    }
                                    FilterChip(
                                        selected = TARGET_PERSONAL in selectedDestinations,
                                        onClick = {
                                            destinationsManuallyChanged = true
                                            val next = selectedDestinations.toMutableSet()
                                            val hasAnyHousehold = next.any { it.startsWith(TARGET_HOUSEHOLD_PREFIX) }
                                            if (TARGET_PERSONAL in next && hasAnyHousehold) {
                                                next.remove(TARGET_PERSONAL)
                                                next.removeAll { it.startsWith(TARGET_GROUP_PREFIX) }
                                            } else {
                                                next.add(TARGET_PERSONAL)
                                            }
                                            selectedDestinations = next
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Personal Vault") },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("editor_dest_personal_chip")
                                    )
                                    vaultGroups.forEach { group ->
                                        val token = groupTargetToken(group.id)
                                        FilterChip(
                                            selected = token in selectedDestinations,
                                            onClick = {
                                                destinationsManuallyChanged = true
                                                val next = selectedDestinations.toMutableSet()
                                                if (token in next) {
                                                    next.remove(token)
                                                } else {
                                                    next.add(token)
                                                    next.add(TARGET_PERSONAL)
                                                }
                                                selectedDestinations = next
                                            },
                                            leadingIcon = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(vaultGroupColor(group.colorKey))
                                                )
                                            },
                                            label = { Text(group.name) },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            } else {
                                // Show all vaults already synced with this receipt
                                val syncedVaultLabels = buildList {
                                    if (TARGET_PERSONAL in linkedVaultTokens) add("Personal Vault")
                                    households.forEach { hh ->
                                        if (householdTargetToken(hh.id) in linkedVaultTokens) add(hh.name)
                                    }
                                }
                                if (syncedVaultLabels.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (syncedVaultLabels.size > 1) {
                                                "Auto-syncing edits & photos across: ${syncedVaultLabels.joinToString(", ")}"
                                            } else {
                                                "Saved in: ${syncedVaultLabels.first()}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Personal Sub-Groups
                                if (!isViewingShared && vaultGroups.isNotEmpty()) {
                                    Text(
                                        text = "Personal Sub-Groups",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        vaultGroups.forEach { group ->
                                            val token = groupTargetToken(group.id)
                                            FilterChip(
                                                selected = token in selectedDestinations,
                                                onClick = {
                                                    val next = selectedDestinations.toMutableSet()
                                                    if (token in next) next.remove(token) else next.add(token)
                                                    selectedDestinations = next
                                                },
                                                leadingIcon = {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(vaultGroupColor(group.colorKey))
                                                    )
                                                },
                                                label = { Text(group.name) },
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                        }
                                    }
                                }

                                // Allow linking to additional vaults that don't already have this receipt
                                val unlinkedScopes = buildList<Pair<String?, String>> {
                                    if (isViewingShared && TARGET_PERSONAL !in linkedVaultTokens) {
                                        add(null to "Personal Vault")
                                    }
                                    households.forEach { hh ->
                                        if (hh.id != activeHouseholdId && householdTargetToken(hh.id) !in linkedVaultTokens) {
                                            add(hh.id to hh.name)
                                        }
                                    }
                                }
                                if (unlinkedScopes.isNotEmpty()) {
                                    Text(
                                        text = "Also copy & link to",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        unlinkedScopes.forEach { (scopeHhId, label) ->
                                            val isSelected = scopeHhId in additionalCopyTargetScopes
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    val next = additionalCopyTargetScopes.toMutableSet()
                                                    if (isSelected) next.remove(scopeHhId) else next.add(scopeHhId)
                                                    additionalCopyTargetScopes = next
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        if (scopeHhId == null) Icons.Rounded.Lock else Icons.Rounded.Groups,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = { Text(label) },
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("editor_cross_copy_${scopeHhId ?: "personal"}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Core Merchant & Date
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Receipt Overview",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = merchantName,
                            onValueChange = {
                                merchantName = it.take(120)
                                validationError = null
                            },
                            label = {
                                Text(
                                    when (receiptType) {
                                        ReceiptType.GAS -> "Fuel Station Name *"
                                        ReceiptType.GROCERY -> "Store Name *"
                                        ReceiptType.TRANSIT -> "Transit Provider *"
                                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                                            "Clinic / Optical Store *"
                                        } else {
                                            "Pharmacy / Clinic Name *"
                                        }
                                        ReceiptType.WARRANTY -> "Retailer / Store Name *"
                                        ReceiptType.MISC -> "Merchant / Payee Name *"
                                    }
                                )
                            },
                            placeholder = {
                                Text(
                                    when (receiptType) {
                                        ReceiptType.GAS -> "Petro-Canada, Shell…"
                                        ReceiptType.GROCERY -> "Superstore, Costco…"
                                        ReceiptType.TRANSIT -> "TransLink, BC Ferries, Yellow Cab…"
                                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                                            "Optometrist, LensCrafters, Pearle Vision, Costco Optical…"
                                        } else {
                                            "Shoppers Drug Mart, London Drugs, Rexall…"
                                        }
                                        ReceiptType.WARRANTY -> "Best Buy, Costco, Home Depot, Apple…"
                                        ReceiptType.MISC -> "Home Depot, Cactus Club, Vet Clinic…"
                                    }
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_merchant_input")
                        )

                        OutlinedButton(
                            onClick = { showDatePicker = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("editor_date_button")
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(formatDisplayDate(purchaseDate))
                        }
                    }
                }

                // Payment & Buyer Card (with Card-Last-4 Auto-Fill!)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Text("Payment & Person", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = paymentMethod,
                                onValueChange = { paymentMethod = it.take(60) },
                                label = { Text("Payment Method") },
                                placeholder = { Text("Visa, Debit, Cash") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = cardLast4,
                                onValueChange = { input ->
                                    applyCardLookup(input.filter(Char::isDigit).take(4))
                                },
                                label = { Text("Last 4") },
                                placeholder = { Text("4242") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.7f)
                                    .testTag("editor_card_last4_input")
                            )
                        }

                        if (autoMatchedCard != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Auto-filled from card •••• ${autoMatchedCard!!.cardLast4}: ${autoMatchedCard!!.personName} (${autoMatchedCard!!.personInitials})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        } else if (cardLast4.length == 4 && buyerInitials.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    onQuickSaveCard(
                                        CardProfile(
                                            cardLast4 = cardLast4,
                                            cardLabel = paymentMethod.trim(),
                                            personInitials = buyerInitials.trim().uppercase(Locale.US),
                                            personName = buyerName.trim().ifBlank { buyerInitials.trim().uppercase(Locale.US) }
                                        )
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save •••• $cardLast4 → ${buyerInitials.uppercase(Locale.US)} to Cards tab")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = buyerInitials,
                                onValueChange = { buyerInitials = it.uppercase(Locale.US).take(6) },
                                label = { Text("Initials") },
                                placeholder = { Text("DS") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.45f)
                                    .testTag("editor_buyer_initials_input")
                            )
                            OutlinedTextField(
                                value = buyerName,
                                onValueChange = { buyerName = it.take(60) },
                                label = { Text("Buyer Name") },
                                placeholder = { Text("Alex Morgan") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.55f)
                            )
                        }

                        // Quick pick chips from registered people
                        if (cardProfiles.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                cardProfiles.forEach { profile ->
                                    FilterChip(
                                        selected = cardLast4 == profile.cardLast4 && buyerInitials == profile.personInitials,
                                        onClick = {
                                            cardLast4 = profile.cardLast4
                                            buyerInitials = profile.personInitials
                                            buyerName = profile.personName
                                            autoMatchedCard = profile
                                            if (profile.cardLabel.isNotBlank()) paymentMethod = profile.cardLabel
                                        },
                                        label = { Text("${profile.personInitials} ••••${profile.cardLast4}") },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Location Card (Region / Province-State / Country)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            Text("Location (for price sorting)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = region,
                                onValueChange = { region = it.take(80) },
                                label = { Text("City / Region") },
                                placeholder = { Text("Toronto") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = provinceState,
                                onValueChange = { provinceState = it.take(60) },
                                label = { Text("Prov / State") },
                                placeholder = { Text("ON / CA") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = country,
                                onValueChange = { country = it.take(60) },
                                label = { Text("Country") },
                                placeholder = { Text("Canada / USA") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.5f)
                            )
                            OutlinedTextField(
                                value = merchantAddress,
                                onValueChange = { merchantAddress = it.take(200) },
                                label = { Text("Street Address") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.5f)
                            )
                        }
                    }
                }

                // Gas Telemetry & Garage Vehicle Section
                if (receiptType == ReceiptType.GAS) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = FuelAmber, modifier = Modifier.size(20.dp))
                                Text("Fuel & Vehicle Details", style = MaterialTheme.typography.titleSmall, color = FuelAmber)
                            }

                            // Garage Vehicle Selector
                            Text("Vehicle from Garage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (vehicles.isEmpty()) {
                                Text(
                                    text = "No cars in Garage yet. Add vehicles in the Garage tab to track MPG / L/100km.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    vehicles.forEach { car ->
                                        val isSel = selectedVehicleId == car.id
                                        FilterChip(
                                            selected = isSel,
                                            onClick = {
                                                if (isSel) {
                                                    selectedVehicleId = ""
                                                    selectedVehicleName = ""
                                                } else {
                                                    selectedVehicleId = car.id
                                                    selectedVehicleName = car.name
                                                    distanceUnit = car.distanceUnit
                                                    fuelUnit = car.fuelUnit
                                                    if (fuelGrade.isBlank()) fuelGrade = car.defaultFuelGrade
                                                }
                                            },
                                            label = { Text(car.name) },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.DirectionsCar, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            }

                            // Fuel Volume Unit Toggle (L vs gal)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                FuelUnit.entries.forEachIndexed { idx, unit ->
                                    SegmentedButton(
                                        selected = fuelUnit == unit,
                                        onClick = { fuelUnit = unit },
                                        shape = SegmentedButtonDefaults.itemShape(idx, FuelUnit.entries.size)
                                    ) {
                                        Text(if (unit == FuelUnit.L) "Liters (L)" else "Gallons (gal)")
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = volumeText,
                                    onValueChange = { volumeText = filterDecimal(it) },
                                    label = { Text(if (fuelUnit == FuelUnit.L) "Liters" else "Gallons") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_volume_input")
                                )
                                OutlinedTextField(
                                    value = priceUnitText,
                                    onValueChange = { priceUnitText = filterDecimal(it) },
                                    label = { Text("Price (${fuelUnit.priceLabel})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("editor_ppu_input")
                                )
                            }

                            // Odometer Unit Toggle (km vs miles)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                DistanceUnit.entries.forEachIndexed { idx, unit ->
                                    SegmentedButton(
                                        selected = distanceUnit == unit,
                                        onClick = { distanceUnit = unit },
                                        shape = SegmentedButtonDefaults.itemShape(idx, DistanceUnit.entries.size)
                                    ) {
                                        Text(if (unit == DistanceUnit.KM) "Distance in km" else "Distance in miles")
                                    }
                                }
                            }

                            val currentOdoVal = odometerText.toDoubleOrNull() ?: 0.0
                            val currentTripVal = distanceTraveledText.toDoubleOrNull() ?: 0.0
                            val currentOdoKm = if (currentOdoVal <= 0.0) 0.0 else if (distanceUnit == DistanceUnit.KM) currentOdoVal else currentOdoVal * KM_PER_MILE
                            val cleanDate = sanitizeIsoDate(purchaseDate)

                            val prevOdoReceipt = remember(allReceipts, selectedVehicleId, initialReceipt.id, cleanDate, currentOdoKm) {
                                findPreviousOdometerReceipt(
                                    allReceipts = allReceipts,
                                    vehicleId = selectedVehicleId,
                                    currentReceiptId = initialReceipt.id,
                                    currentDate = cleanDate,
                                    currentOdoKm = currentOdoKm
                                )
                            }
                            val nextOdoReceipt = remember(allReceipts, selectedVehicleId, initialReceipt.id, cleanDate, currentOdoKm) {
                                findNextOdometerReceipt(
                                    allReceipts = allReceipts,
                                    vehicleId = selectedVehicleId,
                                    currentReceiptId = initialReceipt.id,
                                    currentDate = cleanDate,
                                    currentOdoKm = currentOdoKm
                                )
                            }
                            val prevOdoInUnit = prevOdoReceipt?.let { prev ->
                                if (distanceUnit == DistanceUnit.KM) prev.odometerKm else prev.odometerMiles
                            }
                            val nextOdoInUnit = nextOdoReceipt?.let { next ->
                                if (distanceUnit == DistanceUnit.KM) next.odometerKm else next.odometerMiles
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = odometerText,
                                    onValueChange = { odometerText = filterDecimalOnePlace(it, maxIntDigits = 7) },
                                    label = { Text("Total Odometer (${distanceUnit.shortLabel})") },
                                    placeholder = { Text(if (prevOdoInUnit != null) formatPlainDecimal(prevOdoInUnit, 1) else "e.g. 94210.5") },
                                    supportingText = { Text("Lifetime dashboard reading (optional)") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Speed, contentDescription = "Total odometer")
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_odometer_input")
                                )

                                OutlinedTextField(
                                    value = distanceTraveledText,
                                    onValueChange = { distanceTraveledText = filterDecimalOnePlace(it, maxIntDigits = 5) },
                                    label = { Text("Trip / Manual Distance (${distanceUnit.shortLabel})") },
                                    placeholder = { Text("e.g. 485.2") },
                                    supportingText = { Text("Distance since last fill-up or written on receipt (optional)") },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Route, contentDescription = "Trip or manual distance")
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("editor_distance_traveled_input")
                                )

                                val hasOdo = odometerText.isNotBlank()
                                val hasTrip = distanceTraveledText.isNotBlank()
                                if ((hasOdo || hasTrip) && odometerText != distanceTraveledText) {
                                    val swapLabel = when {
                                        hasOdo && !hasTrip -> "Move reading to Trip / Manual"
                                        !hasOdo && hasTrip -> "Move reading to Total Odometer"
                                        else -> "Swap Odometer ↔ Trip"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = {
                                                val prevOdo = odometerText
                                                odometerText = distanceTraveledText
                                                distanceTraveledText = prevOdo
                                            },
                                            modifier = Modifier.testTag("editor_swap_odo_trip")
                                        ) {
                                            Icon(
                                                Icons.Rounded.SwapVert,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(swapLabel)
                                        }
                                    }
                                }
                            }

                            // Date-aware odometer <-> trip distance helper banner
                            if (prevOdoReceipt != null && prevOdoInUnit != null && prevOdoInUnit > 0.0) {
                                val deltaFromOdo = if (currentOdoVal > prevOdoInUnit) {
                                    (currentOdoVal - prevOdoInUnit).roundCurrency(1)
                                } else null
                                val estimatedOdo = if (currentTripVal > 0.0) {
                                    (prevOdoInUnit + currentTripVal).roundCurrency(1)
                                } else null
                                val prevDateLabel = formatDisplayDate(prevOdoReceipt.purchaseDate)

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Calculate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        when {
                                            deltaFromOdo != null && currentTripVal <= 0.0 -> {
                                                Text(
                                                    text = "Using odometer vs $prevDateLabel (${formatDistance(prevOdoInUnit, distanceUnit)}): +${formatPlainDecimal(deltaFromOdo, 1)} ${distanceUnit.shortLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { distanceTraveledText = formatPlainDecimal(deltaFromOdo, 1) },
                                                    modifier = Modifier.testTag("editor_apply_calc_distance")
                                                ) {
                                                    Text("Fill")
                                                }
                                            }
                                            estimatedOdo != null && currentOdoVal <= 0.0 -> {
                                                Text(
                                                    text = "Using manual trip • Est. odometer vs $prevDateLabel: ${formatDistance(estimatedOdo, distanceUnit)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { odometerText = formatPlainDecimal(estimatedOdo, 1) },
                                                    modifier = Modifier.testTag("editor_apply_calc_odometer")
                                                ) {
                                                    Text("Fill")
                                                }
                                            }
                                            deltaFromOdo != null && currentTripVal > 0.0 -> {
                                                Text(
                                                    text = "Using manual trip (${formatPlainDecimal(currentTripVal, 1)} ${distanceUnit.shortLabel}) • Odo diff vs $prevDateLabel: +${formatPlainDecimal(deltaFromOdo, 1)} ${distanceUnit.shortLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                            else -> {
                                                val nextHint = if (nextOdoReceipt != null && nextOdoInUnit != null) {
                                                    " • Next: ${formatDistance(nextOdoInUnit, distanceUnit)} (${formatDisplayDate(nextOdoReceipt.purchaseDate)})"
                                                } else ""
                                                Text(
                                                    text = "Prev reading ($prevDateLabel): ${formatDistance(prevOdoInUnit, distanceUnit)}$nextHint",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else if (nextOdoReceipt != null && nextOdoInUnit != null && nextOdoInUnit > 0.0) {
                                val nextDateLabel = formatDisplayDate(nextOdoReceipt.purchaseDate)
                                val estimatedOdoFromNext = if (currentTripVal > 0.0 && nextOdoInUnit > currentTripVal) {
                                    (nextOdoInUnit - currentTripVal).roundCurrency(1)
                                } else null
                                val legToNext = if (currentOdoVal > 0.0 && nextOdoInUnit > currentOdoVal) {
                                    (nextOdoInUnit - currentOdoVal).roundCurrency(1)
                                } else null

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Calculate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        when {
                                            estimatedOdoFromNext != null && currentOdoVal <= 0.0 -> {
                                                Text(
                                                    text = "No earlier odometer before ${formatDisplayDate(cleanDate)} — using manual trip. Est. odo before $nextDateLabel: ${formatDistance(estimatedOdoFromNext, distanceUnit)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { odometerText = formatPlainDecimal(estimatedOdoFromNext, 1) },
                                                    modifier = Modifier.testTag("editor_apply_calc_odometer")
                                                ) {
                                                    Text("Fill")
                                                }
                                            }
                                            legToNext != null -> {
                                                Text(
                                                    text = "Oldest reading for this date (baseline) • Leg to $nextDateLabel (${formatDistance(nextOdoInUnit, distanceUnit)}): +${formatPlainDecimal(legToNext, 1)} ${distanceUnit.shortLabel}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = "No earlier odometer before ${formatDisplayDate(cleanDate)} — will use trip distance (next reading $nextDateLabel: ${formatDistance(nextOdoInUnit, distanceUnit)}).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "No prior odometer for this date — enter trip distance, odometer, or both (up to .1 decimal).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Text("Fuel Grade", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FUEL_GRADES.forEach { grade ->
                                    FilterChip(
                                        selected = fuelGrade.equals(grade, ignoreCase = true),
                                        onClick = { fuelGrade = if (fuelGrade == grade) "" else grade },
                                        label = { Text(grade) },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Grocery / Transit / Prescription / Warranty / Misc Line Items Section
                if (
                    receiptType == ReceiptType.GROCERY ||
                    receiptType == ReceiptType.TRANSIT ||
                    receiptType == ReceiptType.PRESCRIPTION ||
                    receiptType == ReceiptType.WARRANTY ||
                    receiptType == ReceiptType.MISC ||
                    lineItems.isNotEmpty()
                ) {
                    val itemsTint = when (receiptType) {
                        ReceiptType.TRANSIT -> TransitBlue
                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) EyeCareIndigo else RxViolet
                        ReceiptType.WARRANTY -> WarrantyTeal
                        ReceiptType.MISC -> MiscSlate
                        else -> GrocerySage
                    }
                    val itemsIcon = when (receiptType) {
                        ReceiptType.TRANSIT -> Icons.Rounded.DirectionsTransit
                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) Icons.Rounded.Visibility else Icons.Rounded.Medication
                        ReceiptType.WARRANTY -> Icons.Rounded.Shield
                        ReceiptType.MISC -> Icons.Rounded.Category
                        else -> Icons.Rounded.ShoppingBasket
                    }
                    val sectionTitle = when (receiptType) {
                        ReceiptType.TRANSIT -> "Fares & Tickets (${lineItems.size})"
                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                            "Vision & Optical Items (${lineItems.size})"
                        } else {
                            "Medications & Rx Items (${lineItems.size})"
                        }
                        ReceiptType.WARRANTY -> "Covered Items & Add-ons (${lineItems.size})"
                        else -> "Line Items (${lineItems.size})"
                    }
                    val emptyHint = when (receiptType) {
                        ReceiptType.TRANSIT -> "Optional: break down Compass loads, ferry passenger/vehicle fares, or taxi charges."
                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                            "Optional: break down eye exam fees, contact lens boxes, frames, lenses, or coatings."
                        } else {
                            "Optional: break down Rx numbers, DINs, medications, or dispensing fees for tax claims."
                        }
                        ReceiptType.WARRANTY -> "Optional: list product, protection plan, or accessories covered by this receipt."
                        ReceiptType.MISC -> "Optional: break down individual items or services on this receipt."
                        else -> "No line items yet. Add items manually or scan a grocery receipt photo."
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    Icon(itemsIcon, contentDescription = null, tint = itemsTint, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = sectionTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = itemsTint
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        editingItemIndex = null
                                        showAddItemDialog = true
                                    },
                                    modifier = Modifier.testTag("editor_add_line_item_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add")
                                }
                            }

                            if (lineItems.isEmpty()) {
                                Text(
                                    text = emptyHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                lineItems.forEachIndexed { idx, item ->
                                    if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val isGroupedUnpriced = item.lineTotal == 0.0 && item.unitPrice == 0.0
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = if (isGroupedUnpriced) {
                                                    "Qty ${formatPlainDecimal(item.quantity, 2)} • ${item.itemCategory} • Grouped"
                                                } else {
                                                    "${formatPlainDecimal(item.quantity, 2)} × ${formatCurrency(item.unitPrice)} • ${item.itemCategory}"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = if (isGroupedUnpriced) "Incl." else formatCurrency(item.lineTotal),
                                            style = monoAmountStyle(14f, FontWeight.SemiBold),
                                            color = if (isGroupedUnpriced) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(onClick = { editingItemIndex = idx; showAddItemDialog = true }) {
                                            Icon(Icons.Rounded.Calculate, contentDescription = "Edit item", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { lineItems.removeAt(idx) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_remove_item), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                val itemsSum = lineItems.sumOf { it.lineTotal }.roundCurrency(2)
                                TextButton(
                                    onClick = {
                                        subtotalText = formatPlainDecimal(itemsSum)
                                        val tax = taxText.toDoubleOrNull() ?: 0.0
                                        totalText = formatPlainDecimal((itemsSum + tax).roundCurrency(2))
                                    },
                                    modifier = Modifier.align(Alignment.End)
                                ) { Text("Use items sum (${formatCurrency(itemsSum)}) as subtotal") }
                            }
                        }
                    }
                }

                // Amounts Card
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Amounts", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = subtotalText,
                                onValueChange = { subtotalText = filterDecimal(it) },
                                label = { Text("Subtotal ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = taxText,
                                onValueChange = { taxText = filterDecimal(it) },
                                label = { Text("Tax ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = totalText,
                            onValueChange = {
                                totalText = filterDecimal(it)
                                validationError = null
                            },
                            label = { Text("Total Paid ($) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            textStyle = monoAmountStyle(18f, FontWeight.Bold),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("editor_total_input")
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(500) },
                            label = {
                                Text(
                                    when (receiptType) {
                                        ReceiptType.TRANSIT -> "Notes (route, zone, sailing, pickup/drop-off)"
                                        ReceiptType.PRESCRIPTION -> if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                                            "Notes (OD/OS power, patient, insurance, tax year)"
                                        } else {
                                            "Notes (Rx #, patient name, tax year)"
                                        }
                                        ReceiptType.WARRANTY -> "Notes (claim instructions, coverage exclusions, policy #)"
                                        else -> "Notes (optional)"
                                    }
                                )
                            },
                            placeholder = when (receiptType) {
                                ReceiptType.TRANSIT -> {
                                    { Text("e.g. Tsawwassen–Swartz Bay, Zone 2 SkyTrain, YVR taxi") }
                                }
                                ReceiptType.PRESCRIPTION -> {
                                    if (prescriptionCategory == PrescriptionCategory.EYE_CARE) {
                                        { Text("e.g. Eye exam + 6-pack contacts • Patient: Alex • Tax deductible") }
                                    } else {
                                        { Text("e.g. Rx #482910 • Patient: Alex • Tax deductible") }
                                    }
                                }
                                ReceiptType.WARRANTY -> {
                                    { Text("e.g. 2-year manufacturer warranty • Register at brand website") }
                                }
                                else -> null
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Sticky Save / Cancel Bar
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { requestBack() },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("editor_cancel_button")
                    ) {
                        Text(if (hasUnsavedChanges) "Discard" else "Back", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = {
                            val candidate = buildCurrentReceipt()
                            when {
                                candidate.merchantName.isBlank() -> validationError = "Please enter a store, pharmacy, station, or merchant name."
                                candidate.total <= 0.0 -> validationError = "Please enter a receipt total greater than $0.00."
                                else -> {
                                    validationError = null
                                    val resolvedDest = resolveSaveDestination(
                                        tokens = selectedDestinations,
                                        validHouseholdIds = validHouseholdIds,
                                        activeHouseholdId = activeHouseholdId
                                    )
                                    onSave(candidate, photos.toList(), photosModified, resolvedDest, additionalCopyTargetScopes)
                                }
                            }
                        },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("editor_save_button")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.5.dp)
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isNew) "Save Receipt" else "Save Changes", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                            val newDate = fmt.format(Date(millis))
                            purchaseDate = newDate
                            if (receiptType == ReceiptType.WARRANTY && !warrantyLifetime) {
                                val m = currentWarrantyTotalMonths()
                                if (m > 0) {
                                    warrantyExpiryDate = computeWarrantyExpiryDate(newDate, m)
                                }
                            }
                        }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = datePickerState) }
    }

    if (showWarrantyExpiryPicker) {
        val expiryPickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showWarrantyExpiryPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = expiryPickerState.selectedDateMillis
                        if (millis != null) {
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
                            warrantyExpiryDate = fmt.format(Date(millis))
                        }
                        showWarrantyExpiryPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showWarrantyExpiryPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = expiryPickerState) }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Receipt?") },
            text = { Text("This will permanently remove \"${merchantName.ifBlank { "this receipt" }}\" from your cloud ledger.") },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDelete(initialReceipt.id) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(if (isNew) "Discard Receipt?" else "Discard Unsaved Changes?") },
            text = {
                Text(
                    if (isNew) "This receipt hasn't been saved yet. Going back will lose the entered details."
                    else "You have unsaved changes to this receipt. Leaving now will discard your edits."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("editor_confirm_discard_button")
                ) { Text("Discard") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDiscardConfirm = false },
                    modifier = Modifier.testTag("editor_keep_editing_button")
                ) { Text("Keep Editing") }
            }
        )
    }

    if (showAddItemDialog) {
        val existing = editingItemIndex?.let { lineItems.getOrNull(it) }
        LineItemDialog(
            initial = existing,
            onDismiss = { showAddItemDialog = false },
            onConfirm = { newItem ->
                val idx = editingItemIndex
                if (idx != null && idx in lineItems.indices) lineItems[idx] = newItem
                else if (lineItems.size < 100) lineItems.add(newItem)
                showAddItemDialog = false
            }
        )
    }

    if (showFullPhoto && photos.isNotEmpty()) {
        FullScreenReceiptPhotoDialog(
            photos = photos.toList(),
            initialIndex = fullPhotoInitialIndex,
            title = merchantName.ifBlank { "Receipt Copy" },
            onDismiss = { showFullPhoto = false }
        )
    }

    // Prompt when user adds an extra photo (slots 2-5): Attach only vs Scan & Append
    val extraChoice = pendingExtraPhotoChoice
    if (extraChoice != null) {
        AlertDialog(
            onDismissRequest = { pendingExtraPhotoChoice = null },
            title = { Text("Extra Photo Attached") },
            text = {
                Text(
                    if (hasCustomApiKey) {
                        "Photo #${photos.size} has been added to this receipt. Would you like to keep it as a photo copy only, or scan it with AI to append items and notes?"
                    } else {
                        "Photo #${photos.size} has been attached. To scan extra photos with AI and append items or notes, add your Gemini API key in Settings & About after saving this receipt."
                    }
                )
            },
            confirmButton = {
                if (hasCustomApiKey) {
                    Button(
                        onClick = {
                            val targetUri = extraChoice.first
                            pendingExtraPhotoChoice = null
                            isScanningExtraPhoto = true
                            onScanExtraPhoto(targetUri) { res ->
                                isScanningExtraPhoto = false
                                res.onSuccess { extracted ->
                                    pendingExtraScanResult = extracted
                                }.onFailure { err ->
                                    onMessage(err.localizedMessage ?: "AI scan failed. Photo is still attached.")
                                }
                            }
                        },
                        modifier = Modifier.testTag("extra_photo_scan_append_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan & Append")
                    }
                } else {
                    Button(
                        onClick = { pendingExtraPhotoChoice = null },
                        modifier = Modifier.testTag("extra_photo_keep_only_button")
                    ) {
                        Text("Keep Photo Only")
                    }
                }
            },
            dismissButton = {
                if (hasCustomApiKey) {
                    TextButton(
                        onClick = { pendingExtraPhotoChoice = null },
                        modifier = Modifier.testTag("extra_photo_attach_only_button")
                    ) {
                        Text("Attach Photo Only")
                    }
                }
            }
        )
    }

    if (isScanningExtraPhoto) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Scanning Extra Photo…") },
            text = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                    Text("Extracting items, notes & amounts to merge with this receipt.")
                }
            },
            confirmButton = {}
        )
    }

    // Confirmation dialog before merging extra-photo AI scan into current receipt
    val scannedExtra = pendingExtraScanResult
    if (scannedExtra != null) {
        val currentTotalNum = totalText.toDoubleOrNull() ?: 0.0
        val currentCleanDate = sanitizeIsoDate(purchaseDate)
        val today = todayIsoDate()
        val canUpgradeCategory = scannedExtra.parsedType != receiptType &&
            (receiptType == ReceiptType.MISC || (receiptType == ReceiptType.GROCERY && lineItems.isEmpty())) &&
            (scannedExtra.parsedType == ReceiptType.PRESCRIPTION || scannedExtra.parsedType == ReceiptType.WARRANTY || scannedExtra.parsedType == ReceiptType.TRANSIT)
        val canUpgradeRxSub = !canUpgradeCategory &&
            receiptType == ReceiptType.PRESCRIPTION &&
            scannedExtra.parsedType == ReceiptType.PRESCRIPTION &&
            prescriptionCategory == PrescriptionCategory.PHARMACY &&
            scannedExtra.isEyeCare
        val hasMissingPayment = (paymentMethod.isBlank() && scannedExtra.paymentMethod.isNotBlank()) ||
            (cardLast4.isBlank() && scannedExtra.cardLast4.isNotBlank())
        val hasMissingLocation = (merchantAddress.isBlank() && scannedExtra.merchantAddress.isNotBlank()) ||
            (region.isBlank() && scannedExtra.region.isNotBlank()) ||
            (provinceState.isBlank() && scannedExtra.provinceState.isNotBlank()) ||
            (country.isBlank() && scannedExtra.country.isNotBlank())
        val isGenericMerchant = merchantName.isBlank() ||
            merchantName.trim().lowercase(Locale.US) in setOf("merchant", "untitled receipt", "grocery store", "pharmacy", "eye care clinic")
        val hasBetterMerchant = isGenericMerchant && scannedExtra.merchantName.isNotBlank() &&
            !scannedExtra.merchantName.equals(merchantName.trim(), ignoreCase = true)
        val hasDifferentDate = scannedExtra.purchaseDate.isNotBlank() &&
            scannedExtra.purchaseDate != currentCleanDate &&
            currentCleanDate == today
        val hasScannedAmounts = scannedExtra.total > 0.0 || scannedExtra.subtotal > 0.0 || scannedExtra.tax > 0.0

        var upgradeCategory by remember(scannedExtra) { mutableStateOf(canUpgradeCategory || canUpgradeRxSub) }
        var appendItems by remember(scannedExtra) { mutableStateOf(scannedExtra.lineItems.isNotEmpty()) }
        var appendNotes by remember(scannedExtra) { mutableStateOf(true) }
        var fillMissingDetails by remember(scannedExtra) { mutableStateOf(hasMissingPayment || hasMissingLocation || hasBetterMerchant) }
        var updateDate by remember(scannedExtra) { mutableStateOf(hasDifferentDate) }
        // 0 = Keep current, 1 = Replace with scanned, 2 = Add scanned
        var totalMergeMode by remember(scannedExtra) {
            mutableIntStateOf(if (currentTotalNum <= 0.0 && hasScannedAmounts) 1 else 0)
        }

        val scannedCategoryLabel = when {
            scannedExtra.isEyeCare -> "Prescriptions (Eye Care)"
            else -> scannedExtra.parsedType.displayLabel
        }
        val extraNotePreview = remember(scannedExtra) {
            buildList {
                if (scannedExtra.merchantName.isNotBlank() && !scannedExtra.merchantName.equals(merchantName.trim(), ignoreCase = true)) {
                    add("Extra photo: ${scannedExtra.merchantName}")
                }
                if (scannedExtra.notes.isNotBlank()) add(scannedExtra.notes.trim())
                if (scannedExtra.warrantyProduct.isNotBlank()) add("Product: ${scannedExtra.warrantyProduct}")
                if (scannedExtra.warrantySerial.isNotBlank()) add("Serial/Model: ${scannedExtra.warrantySerial}")
                if (scannedExtra.warrantyMonths > 0) add("Warranty: ${formatWarrantyTerm(scannedExtra.warrantyMonths, scannedExtra.warrantyLifetime)}")
            }.joinToString(" • ")
        }
        val missingPreview = remember(scannedExtra, hasMissingPayment, hasMissingLocation, hasBetterMerchant) {
            buildList {
                if (hasBetterMerchant) add(scannedExtra.merchantName)
                if (hasMissingPayment) {
                    val pay = listOf(
                        scannedExtra.paymentMethod.takeIf { paymentMethod.isBlank() && it.isNotBlank() },
                        scannedExtra.cardLast4.takeIf { cardLast4.isBlank() && it.isNotBlank() }?.let { "••$it" }
                    ).filterNotNull().joinToString(" ")
                    if (pay.isNotBlank()) add(pay)
                }
                if (hasMissingLocation) {
                    val loc = listOf(scannedExtra.region, scannedExtra.provinceState).filter { it.isNotBlank() }.joinToString(", ")
                    if (loc.isNotBlank()) add(loc) else if (scannedExtra.merchantAddress.isNotBlank()) add(scannedExtra.merchantAddress.take(40))
                }
            }.joinToString(" • ")
        }

        AlertDialog(
            onDismissRequest = { pendingExtraScanResult = null },
            title = { Text("Merge Scanned Details?") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Detected: $scannedCategoryLabel from ${scannedExtra.merchantName.ifBlank { "Extra Photo" }}. Pick what to merge into this receipt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canUpgradeCategory || canUpgradeRxSub) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = upgradeCategory,
                                onCheckedChange = { upgradeCategory = it }
                            )
                            Text(
                                text = "Switch category to $scannedCategoryLabel",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (missingPreview.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = fillMissingDetails,
                                onCheckedChange = { fillMissingDetails = it }
                            )
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text("Fill missing payment / location / store", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = missingPreview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (hasDifferentDate) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = updateDate,
                                onCheckedChange = { updateDate = it }
                            )
                            Text(
                                text = "Use invoice date (${formatDisplayDate(scannedExtra.purchaseDate)})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (scannedExtra.lineItems.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = appendItems,
                                onCheckedChange = { appendItems = it }
                            )
                            Text(
                                text = "Append line items (${scannedExtra.lineItems.size})",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    if (extraNotePreview.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Checkbox(
                                checked = appendNotes,
                                onCheckedChange = { appendNotes = it }
                            )
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Text("Append notes / Rx / invoice / Ref# details", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = extraNotePreview.take(200),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (hasScannedAmounts) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Amounts (${formatCurrency(scannedExtra.total)} • Sub ${formatCurrency(scannedExtra.subtotal)} • Tax ${formatCurrency(scannedExtra.tax)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(selected = totalMergeMode == 0, onClick = { totalMergeMode = 0 })
                            Text("Keep current total (${formatCurrency(currentTotalNum)})", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(selected = totalMergeMode == 1, onClick = { totalMergeMode = 1 })
                            Text("Replace with scanned amounts", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(selected = totalMergeMode == 2, onClick = { totalMergeMode = 2 })
                            Text("Add scanned total (+${formatCurrency(scannedExtra.total)})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (upgradeCategory) {
                            if (canUpgradeCategory) {
                                receiptType = scannedExtra.parsedType
                                if (isNew && !destinationsManuallyChanged) {
                                    selectedDestinations = defaultTargetsProvider(scannedExtra.parsedType)
                                }
                            }
                            if (scannedExtra.parsedType == ReceiptType.PRESCRIPTION) {
                                prescriptionCategory = scannedExtra.parsedPrescriptionCategory
                            }
                        }
                        if (fillMissingDetails) {
                            if (hasBetterMerchant) merchantName = scannedExtra.merchantName.take(120)
                            if (paymentMethod.isBlank() && scannedExtra.paymentMethod.isNotBlank()) {
                                paymentMethod = scannedExtra.paymentMethod.take(60)
                            }
                            if (cardLast4.isBlank() && scannedExtra.cardLast4.isNotBlank()) {
                                applyCardLookup(sanitizeCardLast4(scannedExtra.cardLast4))
                            }
                            if (merchantAddress.isBlank() && scannedExtra.merchantAddress.isNotBlank()) {
                                merchantAddress = scannedExtra.merchantAddress.take(200)
                            }
                            if (region.isBlank() && scannedExtra.region.isNotBlank()) {
                                region = scannedExtra.region.take(80)
                            }
                            if (provinceState.isBlank() && scannedExtra.provinceState.isNotBlank()) {
                                provinceState = scannedExtra.provinceState.take(60)
                            }
                            if (country.isBlank() && scannedExtra.country.isNotBlank()) {
                                country = scannedExtra.country.take(60)
                            }
                        }
                        if (updateDate && hasDifferentDate) {
                            purchaseDate = scannedExtra.purchaseDate
                        }
                        if (appendItems && scannedExtra.lineItems.isNotEmpty()) {
                            val remaining = (100 - lineItems.size).coerceAtLeast(0)
                            lineItems.addAll(scannedExtra.lineItems.take(remaining))
                        }
                        if (appendNotes && extraNotePreview.isNotBlank()) {
                            val combined = if (notes.isBlank()) extraNotePreview else "${notes.trim()}\n$extraNotePreview"
                            notes = combined.take(500)
                        }
                        if (warrantyProduct.isBlank() && scannedExtra.warrantyProduct.isNotBlank()) {
                            warrantyProduct = scannedExtra.warrantyProduct.take(120)
                        }
                        if (warrantySerial.isBlank() && scannedExtra.warrantySerial.isNotBlank()) {
                            warrantySerial = scannedExtra.warrantySerial.take(80)
                        }
                        when (totalMergeMode) {
                            1 -> {
                                subtotalText = if (scannedExtra.subtotal > 0.0) formatPlainDecimal(scannedExtra.subtotal) else ""
                                taxText = if (scannedExtra.tax > 0.0) formatPlainDecimal(scannedExtra.tax) else ""
                                totalText = if (scannedExtra.total > 0.0) formatPlainDecimal(scannedExtra.total) else ""
                            }
                            2 -> {
                                val newSub = ((subtotalText.toDoubleOrNull() ?: 0.0) + scannedExtra.subtotal).roundCurrency(2)
                                val newTax = ((taxText.toDoubleOrNull() ?: 0.0) + scannedExtra.tax).roundCurrency(2)
                                val newTot = ((totalText.toDoubleOrNull() ?: 0.0) + scannedExtra.total).roundCurrency(2)
                                if (newSub > 0.0) subtotalText = formatPlainDecimal(newSub)
                                if (newTax > 0.0) taxText = formatPlainDecimal(newTax)
                                if (newTot > 0.0) totalText = formatPlainDecimal(newTot)
                            }
                        }
                        pendingExtraScanResult = null
                        onMessage("Merged selected details from extra photo")
                    },
                    modifier = Modifier.testTag("extra_photo_merge_confirm_button")
                ) {
                    Text("Merge Selected")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExtraScanResult = null }) {
                    Text("Keep Photo Only")
                }
            }
        )
    }
}

@Composable
private fun LineItemDialog(
    initial: ReceiptLineItem?,
    onDismiss: () -> Unit,
    onConfirm: (ReceiptLineItem) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var qtyText by remember { mutableStateOf(if (initial != null) formatPlainDecimal(initial.quantity, 2) else "1") }
    var unitText by remember { mutableStateOf(if (initial != null && initial.unitPrice > 0) formatPlainDecimal(initial.unitPrice, 2) else "") }
    var totalText by remember { mutableStateOf(if (initial != null && initial.lineTotal > 0) formatPlainDecimal(initial.lineTotal, 2) else "") }
    var category by remember { mutableStateOf(initial?.itemCategory ?: "Other") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Line Item" else "Edit Line Item") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Item Name *") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = filterDecimal(it) },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitText,
                        onValueChange = { unitText = filterDecimal(it) },
                        label = { Text("Unit $") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = totalText,
                    onValueChange = { totalText = filterDecimal(it) },
                    label = { Text("Line Total $ (blank = qty × unit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GROCERY_CATEGORIES.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 1.0
                    val unit = unitText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val lineTotal = totalText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: (qty * unit).roundCurrency(2)
                    val resolvedUnit = if (unit > 0.0) unit else (lineTotal / qty).roundCurrency(3)
                    onConfirm(ReceiptLineItem(name.trim(), qty.roundCurrency(3), resolvedUnit, lineTotal.roundCurrency(2), category))
                },
                enabled = name.isNotBlank()
            ) { Text(if (initial == null) "Add" else "Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun filterDecimal(input: String): String {
    val filtered = input.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    return if (firstDot == -1) filtered else filtered.substring(0, firstDot + 1) + filtered.substring(firstDot + 1).replace(".", "")
}

private fun filterDecimalOnePlace(input: String, maxIntDigits: Int = 7): String {
    val cleaned = filterDecimal(input)
    val dotIndex = cleaned.indexOf('.')
    return if (dotIndex == -1) {
        cleaned.take(maxIntDigits)
    } else {
        val intPart = cleaned.substring(0, dotIndex).take(maxIntDigits)
        val fracPart = cleaned.substring(dotIndex + 1).take(1)
        "$intPart.$fracPart"
    }
}

private fun formatPlainDecimal(value: Double, maxDecimals: Int = 2): String {
    if (value == 0.0 || value.isNaN() || value.isInfinite()) return "0"
    val formatted = String.format(Locale.US, "%.${maxDecimals}f", value)
    return if (formatted.contains('.')) formatted.trimEnd('0').trimEnd('.') else formatted
}
