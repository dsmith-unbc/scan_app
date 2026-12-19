package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ReceiptOcrService
import com.example.ai.UserApiKeyStore
import com.example.auth.signOutUser
import com.example.data.Receipt
import com.example.data.ReceiptRepository
import com.example.data.ReceiptSource
import com.example.data.ReceiptType
import com.example.data.configureAppCheck
import com.example.data.isFirebaseInitialized
import com.example.data.todayIsoDate
import com.example.ui.LedgerUiState
import com.example.ui.ReceiptFilter
import com.example.ui.SnapLedgerViewModel
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchImportScreen
import com.example.ui.screens.CardsScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.GarageScreen
import com.example.ui.screens.HouseholdScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LedgerScreen
import com.example.ui.screens.ReceiptEditorScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.theme.SnapLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent BEFORE Compose UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // STEP 2: Enable edge-to-edge layout
        enableEdgeToEdge()

        setContent {
            SnapLedgerTheme {
                AppContent()
            }
        }
    }
}

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LEDGER(R.string.nav_ledger, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_ledger"),
    GARAGE(R.string.nav_garage, Icons.Rounded.DirectionsCar, Icons.Outlined.DirectionsCar, "nav_garage"),
    CARDS(R.string.nav_cards, Icons.Rounded.CreditCard, Icons.Outlined.CreditCard, "nav_cards"),
    INSIGHTS(R.string.nav_insights, Icons.Rounded.Analytics, Icons.Outlined.Analytics, "nav_insights"),
    EXPORT(R.string.nav_export, Icons.Rounded.TableChart, Icons.Outlined.TableChart, "nav_export")
}

private sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object Scan : OverlayRoute
    data object BatchImport : OverlayRoute
    data object Household : OverlayRoute
    data object About : OverlayRoute
    data class Edit(
        val receipt: Receipt,
        val isNew: Boolean,
        val initialImageBytes: ByteArray? = null,
        val batchLocalId: String? = null
    ) : OverlayRoute
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val firebaseReady = remember(context) { isFirebaseInitialized(context) }
    var currentUser by remember(firebaseReady) {
        mutableStateOf<FirebaseUser?>(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }
    var isPreviewMode by remember { mutableStateOf(false) }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose {}
        } else {
            val auth = runCatching { Firebase.auth }.getOrNull()
            if (auth == null) {
                onDispose {}
            } else {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    currentUser = firebaseAuth.currentUser
                    if (firebaseAuth.currentUser != null) {
                        isPreviewMode = false
                    }
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }
        }
    }

    val user = currentUser
    if (user == null && !isPreviewMode) {
        AuthScreen(
            isFirebaseReady = firebaseReady,
            onAuthSuccess = {
                isPreviewMode = false
                currentUser = if (firebaseReady) {
                    runCatching { Firebase.auth.currentUser }.getOrNull()
                } else {
                    null
                }
            },
            onSkipSignIn = { isPreviewMode = true }
        )
    } else {
        val activeUserId = user?.uid ?: "preview"
        key(activeUserId) {
            AuthenticatedShell(
                userId = activeUserId,
                userEmail = user?.email,
                isPreviewMode = user == null,
                onExitPreviewToSignIn = { isPreviewMode = false }
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    userId: String,
    userEmail: String?,
    isPreviewMode: Boolean = false,
    onExitPreviewToSignIn: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) {
        runCatching { CredentialManager.create(context) }.getOrNull()
    }

    val vm: SnapLedgerViewModel = viewModel(
        key = userId,
        factory = viewModelFactory {
            initializer {
                SnapLedgerViewModel(
                    userId = userId,
                    repository = if (isPreviewMode) null else ReceiptRepository(context.applicationContext),
                    ocrService = ReceiptOcrService(UserApiKeyStore(context.applicationContext)),
                    isPreviewMode = isPreviewMode
                )
            }
        }
    )

    val receiptsState by vm.receiptsState.collectAsStateWithLifecycle()
    val vehicles by vm.vehicles.collectAsStateWithLifecycle()
    val cardProfiles by vm.cardProfiles.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by vm.selectedFilter.collectAsStateWithLifecycle()
    val gasSortMode by vm.gasSortMode.collectAsStateWithLifecycle()
    val grocerySortMode by vm.grocerySortMode.collectAsStateWithLifecycle()
    val transitSortMode by vm.transitSortMode.collectAsStateWithLifecycle()
    val prescriptionSortMode by vm.prescriptionSortMode.collectAsStateWithLifecycle()
    val prescriptionSubFilter by vm.prescriptionSubFilter.collectAsStateWithLifecycle()
    val warrantySortMode by vm.warrantySortMode.collectAsStateWithLifecycle()
    val miscSortMode by vm.miscSortMode.collectAsStateWithLifecycle()
    val selectedMiscCategory by vm.selectedMiscCategory.collectAsStateWithLifecycle()
    val scanState by vm.scanState.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val batchItems by vm.batchItems.collectAsStateWithLifecycle()
    val isSavingBatch by vm.isSavingBatch.collectAsStateWithLifecycle()
    val households by vm.households.collectAsStateWithLifecycle()
    val selectedVaultId by vm.selectedVaultId.collectAsStateWithLifecycle()
    val activeHousehold by vm.activeHousehold.collectAsStateWithLifecycle()
    val householdBusy by vm.householdBusy.collectAsStateWithLifecycle()
    val householdError by vm.householdError.collectAsStateWithLifecycle()
    val vaultGroups by vm.vaultGroups.collectAsStateWithLifecycle()
    val userPreferences by vm.userPreferences.collectAsStateWithLifecycle()
    val selectedGroupId by vm.selectedGroupId.collectAsStateWithLifecycle()
    val hasCustomApiKey by vm.hasCustomApiKey.collectAsStateWithLifecycle()
    val customApiKeyPreview by vm.customApiKeyPreview.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.LEDGER) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (val route = overlay) {
        OverlayRoute.Scan -> {
            ScanScreen(
                scanState = scanState,
                hasCustomApiKey = hasCustomApiKey,
                onOpenSettings = {
                    vm.resetScanState()
                    overlay = OverlayRoute.About
                },
                onAnalyzeImage = { uri ->
                    vm.analyzeReceiptPhoto(context, uri) { extracted, imageBytes ->
                        overlay = OverlayRoute.Edit(
                            receipt = extracted,
                            isNew = true,
                            initialImageBytes = imageBytes
                        )
                    }
                },
                onBatchImportImages = { uris ->
                    vm.resetScanState()
                    vm.startBatchImport(context, uris)
                    overlay = OverlayRoute.BatchImport
                },
                onAnalyzeText = { text ->
                    vm.analyzeReceiptText(text) { extracted ->
                        overlay = OverlayRoute.Edit(extracted, isNew = true)
                    }
                },
                onManualEntry = {
                    vm.resetScanState()
                    overlay = OverlayRoute.Edit(
                        receipt = Receipt(
                            purchaseDate = todayIsoDate(),
                            source = ReceiptSource.MANUAL.wireValue
                        ),
                        isNew = true
                    )
                },
                onResetScan = { vm.resetScanState() },
                onBack = {
                    vm.resetScanState()
                    overlay = OverlayRoute.None
                }
            )
        }

        OverlayRoute.BatchImport -> {
            BatchImportScreen(
                items = batchItems,
                isSavingAll = isSavingBatch,
                onAddMorePhotos = { uris -> vm.appendBatchPhotos(context, uris) },
                onReviewItem = { item ->
                    val rec = item.receipt ?: return@BatchImportScreen
                    overlay = OverlayRoute.Edit(
                        receipt = rec,
                        isNew = rec.id.isBlank(),
                        initialImageBytes = item.imageBytes,
                        batchLocalId = item.localId
                    )
                },
                onManualFallback = { item ->
                    overlay = OverlayRoute.Edit(
                        receipt = item.receipt ?: Receipt(
                            purchaseDate = todayIsoDate(),
                            source = ReceiptSource.MANUAL.wireValue,
                            hasImage = item.imageBytes != null
                        ),
                        isNew = true,
                        initialImageBytes = item.imageBytes,
                        batchLocalId = item.localId
                    )
                },
                onRetryItem = { localId -> vm.retryBatchItem(context, localId) },
                onRemoveItem = { localId -> vm.removeBatchItem(localId) },
                onSaveAllReady = { vm.saveAllReadyBatchItems() },
                onClose = {
                    vm.clearBatch()
                    overlay = OverlayRoute.None
                    currentTab = MainTab.LEDGER
                }
            )
        }

        OverlayRoute.Household -> {
            HouseholdScreen(
                currentUserId = userId,
                userEmail = userEmail,
                households = households,
                selectedVaultId = selectedVaultId,
                isBusy = householdBusy,
                errorMessage = householdError,
                vaultGroups = vaultGroups,
                preferences = userPreferences,
                onClearError = vm::clearHouseholdError,
                onCreateHousehold = { name -> vm.createHousehold(name, userEmail) },
                onJoinHousehold = { code -> vm.joinHousehold(code, userEmail) },
                onSelectVault = vm::selectVault,
                onRegenerateInvite = vm::regenerateHouseholdInvite,
                onCopyPersonalData = { hh, onMsg -> vm.copyPersonalToHousehold(hh, onMsg) },
                onCopySharedToPersonal = { hh, onMsg -> vm.copyHouseholdToPersonal(hh, onMsg) },
                onSaveGroup = { grp -> vm.saveVaultGroup(grp) },
                onDeleteGroup = vm::deleteVaultGroup,
                onSaveDefaults = vm::saveDefaultTargets,
                onLeaveOrDelete = { hh -> vm.leaveOrDeleteHousehold(hh) },
                onBack = { overlay = OverlayRoute.None }
            )
        }

        OverlayRoute.About -> {
            val allReceipts = (receiptsState as? LedgerUiState.Success)?.receipts.orEmpty()
            AboutScreen(
                userEmail = userEmail,
                receiptCount = allReceipts.size,
                savedPhotoCount = allReceipts.count { it.hasImage },
                vehicleCount = vehicles.size,
                cardProfileCount = cardProfiles.size,
                hasCustomApiKey = hasCustomApiKey,
                customApiKeyPreview = customApiKeyPreview,
                onSaveCustomApiKey = vm::saveCustomApiKey,
                onClearCustomApiKey = vm::clearCustomApiKey,
                onBack = { overlay = OverlayRoute.None }
            )
        }

        is OverlayRoute.Edit -> {
            val batchId = route.batchLocalId
            ReceiptEditorScreen(
                initialReceipt = route.receipt,
                isNew = route.isNew,
                isSaving = isSaving,
                vehicles = vehicles,
                cardProfiles = cardProfiles,
                allReceipts = (receiptsState as? LedgerUiState.Success)?.receipts.orEmpty(),
                households = households,
                activeHouseholdId = activeHousehold?.id,
                vaultGroups = vaultGroups,
                defaultTargetsProvider = vm::defaultTargetsFor,
                onFindLinkedVaultTokens = vm::findLinkedVaultTokens,
                initialImageBytes = route.initialImageBytes,
                onLoadStoredImages = { recId, imgCount -> vm.loadReceiptImages(recId, imgCount) },
                onCompressPickedImage = { uri, cb -> vm.compressPhotoForEditor(context, uri, cb) },
                onScanExtraPhoto = { uri, cb -> vm.scanExtraPhotoForAppend(context, uri, cb) },
                hasCustomApiKey = hasCustomApiKey,
                onQuickSaveCard = { vm.saveCardProfile(it) },
                onSave = { updated, updatedPhotos, photosChanged, destination, additionalScopes ->
                    if (batchId != null) {
                        vm.saveBatchItem(
                            localId = batchId,
                            receipt = updated,
                            updatedPhotos = updatedPhotos,
                            photosChanged = photosChanged,
                            saveDestination = destination,
                            additionalCopyScopes = additionalScopes
                        ) {
                            overlay = OverlayRoute.BatchImport
                        }
                    } else {
                        vm.saveReceipt(
                            receipt = updated,
                            isNew = route.isNew,
                            updatedPhotos = updatedPhotos,
                            photosChanged = photosChanged,
                            saveDestination = destination,
                            additionalCopyScopes = additionalScopes
                        ) {
                            overlay = OverlayRoute.None
                            currentTab = MainTab.LEDGER
                        }
                    }
                },
                onDelete = { id ->
                    if (batchId != null) {
                        if (id.isNotBlank()) {
                            vm.deleteReceipt(id) {
                                vm.removeBatchItem(batchId)
                                overlay = OverlayRoute.BatchImport
                            }
                        } else {
                            vm.removeBatchItem(batchId)
                            overlay = OverlayRoute.BatchImport
                        }
                    } else {
                        vm.deleteReceipt(id) {
                            overlay = OverlayRoute.None
                        }
                    }
                },
                onBack = {
                    overlay = if (batchId != null) OverlayRoute.BatchImport else OverlayRoute.None
                },
                onMessage = { vm.emitMessage(it) }
            )
        }

        OverlayRoute.None -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (currentTab == MainTab.LEDGER) {
                            ExtendedFloatingActionButton(
                                onClick = { overlay = OverlayRoute.Scan },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DocumentScanner,
                                        contentDescription = stringResource(R.string.cd_scan_receipt)
                                    )
                                },
                                text = { Text(stringResource(R.string.scan_receipt)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_scan_receipt")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            if (isPreviewMode) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Visibility,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Preview Mode — local only",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        TextButton(
                                            onClick = onExitPreviewToSignIn,
                                            modifier = Modifier.testTag("preview_banner_sign_in_button")
                                        ) {
                                            Text("Sign In")
                                        }
                                    }
                                }
                            }

                            when (currentTab) {
                                MainTab.LEDGER -> LedgerScreen(
                                    uiState = receiptsState,
                                    userEmail = userEmail ?: if (isPreviewMode) "Preview Mode" else null,
                                    searchQuery = searchQuery,
                                    selectedFilter = selectedFilter,
                                    gasSortMode = gasSortMode,
                                    grocerySortMode = grocerySortMode,
                                    transitSortMode = transitSortMode,
                                    prescriptionSortMode = prescriptionSortMode,
                                    prescriptionSubFilter = prescriptionSubFilter,
                                    warrantySortMode = warrantySortMode,
                                    miscSortMode = miscSortMode,
                                    selectedMiscCategory = selectedMiscCategory,
                                    onSearchChange = vm::updateSearchQuery,
                                    onFilterChange = vm::selectFilter,
                                    onGasSortChange = vm::selectGasSortMode,
                                    onGrocerySortChange = vm::selectGrocerySortMode,
                                    onTransitSortChange = vm::selectTransitSortMode,
                                    onPrescriptionSortChange = vm::selectPrescriptionSortMode,
                                    onPrescriptionSubFilterChange = vm::selectPrescriptionSubFilter,
                                    onWarrantySortChange = vm::selectWarrantySortMode,
                                    onMiscSortChange = vm::selectMiscSortMode,
                                    onSelectMiscCategory = vm::selectMiscCategory,
                                    onOpenScan = { overlay = OverlayRoute.Scan },
                                    onManualAdd = {
                                        val preselectedType = when (selectedFilter) {
                                            ReceiptFilter.GAS -> ReceiptType.GAS
                                            ReceiptFilter.TRANSIT -> ReceiptType.TRANSIT
                                            ReceiptFilter.PRESCRIPTION -> ReceiptType.PRESCRIPTION
                                            ReceiptFilter.WARRANTY -> ReceiptType.WARRANTY
                                            ReceiptFilter.MISC -> ReceiptType.MISC
                                            ReceiptFilter.GROCERY, ReceiptFilter.ALL -> ReceiptType.GROCERY
                                        }
                                        overlay = OverlayRoute.Edit(
                                            receipt = Receipt(
                                                receiptType = preselectedType.wireValue,
                                                customCategory = if (preselectedType == ReceiptType.MISC) selectedMiscCategory.orEmpty() else "",
                                                purchaseDate = todayIsoDate(),
                                                source = ReceiptSource.MANUAL.wireValue
                                            ),
                                            isNew = true
                                        )
                                    },
                                    onOpenReceipt = { receipt ->
                                        overlay = OverlayRoute.Edit(receipt = receipt, isNew = false)
                                    },
                                    onOpenHousehold = { overlay = OverlayRoute.Household },
                                    onOpenAbout = { overlay = OverlayRoute.About },
                                    onSignOut = {
                                        if (isPreviewMode) {
                                            onExitPreviewToSignIn()
                                        } else {
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope
                                            )
                                        }
                                    },
                                    households = households,
                                    selectedVaultId = selectedVaultId,
                                    onSelectVault = vm::selectVault,
                                    isPreviewMode = isPreviewMode,
                                    vaultGroups = vaultGroups,
                                    selectedGroupId = selectedGroupId,
                                    onSelectGroupId = vm::selectPersonalGroup,
                                    filterAndSort = vm::filterAndSortReceipts,
                                    modifier = Modifier.weight(1f)
                                )

                                MainTab.GARAGE -> GarageScreen(
                                    vehicles = vehicles,
                                    uiState = receiptsState,
                                    onSaveVehicle = vm::saveVehicle,
                                    onDeleteVehicle = vm::deleteVehicle,
                                    onOpenReceipt = { receipt ->
                                        overlay = OverlayRoute.Edit(receipt = receipt, isNew = false)
                                    },
                                    modifier = Modifier.weight(1f)
                                )

                                MainTab.CARDS -> CardsScreen(
                                    cardProfiles = cardProfiles,
                                    uiState = receiptsState,
                                    onSaveCard = vm::saveCardProfile,
                                    onDeleteCard = vm::deleteCardProfile,
                                    modifier = Modifier.weight(1f)
                                )

                                MainTab.INSIGHTS -> InsightsScreen(
                                    uiState = receiptsState,
                                    modifier = Modifier.weight(1f)
                                )

                                MainTab.EXPORT -> ExportScreen(
                                    uiState = receiptsState,
                                    vehicles = vehicles,
                                    onMessage = vm::emitMessage,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
