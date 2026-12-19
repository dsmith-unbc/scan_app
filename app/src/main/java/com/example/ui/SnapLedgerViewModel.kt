package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ReceiptOcrService
import com.example.data.CardProfile
import com.example.data.Household
import com.example.data.MAX_RECEIPT_PHOTOS
import com.example.data.PrescriptionCategory
import com.example.data.Receipt
import com.example.data.ReceiptRepository
import com.example.data.ReceiptType
import com.example.data.SaveDestination
import com.example.data.TARGET_HOUSEHOLD_PREFIX
import com.example.data.TARGET_PERSONAL
import com.example.data.UserPreferences
import com.example.data.VaultGroup
import com.example.data.Vehicle
import com.example.data.WarrantyStatus
import com.example.data.computeWarrantyExpiryDate
import com.example.data.evaluateWarrantyStatus
import com.example.data.householdTargetToken
import com.example.data.resolveSaveDestination
import com.example.data.sanitizeCardLast4
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "SnapLedgerVM"

sealed interface LedgerUiState {
    data object Loading : LedgerUiState
    data class Success(val receipts: List<Receipt>) : LedgerUiState
    data class Error(val message: String) : LedgerUiState
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Analyzing(val previewUri: Uri?, val label: String) : ScanState
    data class Error(val message: String, val previewUri: Uri?) : ScanState
}

enum class BatchItemStatus {
    QUEUED,
    ANALYZING,
    READY,
    FAILED,
    SAVED
}

data class BatchReceiptItem(
    val localId: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val status: BatchItemStatus = BatchItemStatus.QUEUED,
    val receipt: Receipt? = null,
    val imageBytes: ByteArray? = null,
    val errorMessage: String? = null
)

enum class ReceiptFilter(val label: String) {
    ALL("All"),
    GAS("Gas"),
    GROCERY("Grocery"),
    TRANSIT("Transit"),
    PRESCRIPTION("Prescriptions"),
    WARRANTY("Warranties"),
    MISC("Misc")
}

enum class PrescriptionSubFilter(val label: String) {
    ALL("All"),
    PHARMACY("Pharmacy"),
    EYE_CARE("Eye Care")
}

enum class WarrantySortMode(val label: String) {
    EXPIRY("Expiry Date"),
    DATE("Purchase Date"),
    MERCHANT("Product / Store"),
    BUYER("Person")
}

enum class GasSortMode(val label: String) {
    DATE("Date"),
    PRICE_LOW("Lowest Price"),
    PRICE_HIGH("Highest Price"),
    REGION("Region"),
    PROVINCE_STATE("Province/State"),
    COUNTRY("Country")
}

enum class GrocerySortMode(val label: String) {
    DATE("Date"),
    YEAR("Year"),
    MONTH("Month"),
    SEASON("Season"),
    STORE("Store"),
    REGION("Region"),
    BUYER("Person")
}

enum class TransitSortMode(val label: String) {
    DATE("Date"),
    OPERATOR("Provider"),
    REGION("Region"),
    BUYER("Person")
}

enum class PrescriptionSortMode(val label: String) {
    YEAR("Tax Year"),
    DATE("Date"),
    PHARMACY("Pharmacy"),
    BUYER("Person")
}

enum class MiscSortMode(val label: String) {
    DATE("Date"),
    CATEGORY("Category"),
    YEAR("Year"),
    MERCHANT("Merchant"),
    BUYER("Person")
}

@OptIn(ExperimentalCoroutinesApi::class)
class SnapLedgerViewModel(
    private val userId: String,
    private val repository: ReceiptRepository?,
    private val ocrService: ReceiptOcrService = ReceiptOcrService(),
    val isPreviewMode: Boolean = false
) : ViewModel() {

    // In-memory state used ONLY in Preview Mode (zero Firestore calls)
    private val previewReceipts = MutableStateFlow<List<Receipt>>(emptyList())
    private val previewVehicles = MutableStateFlow<List<Vehicle>>(emptyList())
    private val previewCards = MutableStateFlow<List<CardProfile>>(emptyList())
    private val previewGroups = MutableStateFlow<List<VaultGroup>>(emptyList())
    private val previewPrefs = MutableStateFlow(UserPreferences(userId = "preview"))
    private val previewImages = mutableMapOf<String, List<ByteArray>>()

    private val _selectedVaultId = MutableStateFlow<String?>(null)
    private var hasUserSelectedVault = false

    private val _hasCustomApiKey = MutableStateFlow(ocrService.hasCustomApiKey())
    val hasCustomApiKey: StateFlow<Boolean> = _hasCustomApiKey.asStateFlow()

    private val _customApiKeyPreview = MutableStateFlow(ocrService.getCustomApiKeyPreview())
    val customApiKeyPreview: StateFlow<String?> = _customApiKeyPreview.asStateFlow()

    fun saveCustomApiKey(rawKey: String): Boolean {
        val ok = ocrService.saveCustomApiKey(rawKey)
        _hasCustomApiKey.value = ocrService.hasCustomApiKey()
        _customApiKeyPreview.value = ocrService.getCustomApiKeyPreview()
        if (ok) {
            if (_hasCustomApiKey.value) {
                _messages.tryEmit("Gemini API key saved on this device.")
            } else {
                _messages.tryEmit("Custom API key removed. Using built-in AI scanner.")
            }
        } else {
            _messages.tryEmit("Could not save API key securely on this device.")
        }
        return ok
    }

    fun clearCustomApiKey() {
        ocrService.clearCustomApiKey()
        _hasCustomApiKey.value = false
        _customApiKeyPreview.value = null
        _messages.tryEmit("Custom API key removed. Using built-in AI scanner.")
    }

    val households: StateFlow<List<Household>> = (
        if (isPreviewMode || repository == null) flowOf(emptyList())
        else repository.observeHouseholds(userId)
    )
        .map { list ->
            if (!hasUserSelectedVault && _selectedVaultId.value == null && list.isNotEmpty()) {
                _selectedVaultId.value = list.first().id
            } else if (_selectedVaultId.value != null && list.none { it.id == _selectedVaultId.value }) {
                _selectedVaultId.value = list.firstOrNull()?.id
            }
            list
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.e(TAG, "Failed to observe households", error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val activeHouseholdIdFlow: StateFlow<String?> = combine(households, _selectedVaultId) { list, selId ->
        if (selId != null && list.any { it.id == selId }) selId else null
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    val selectedVaultId: StateFlow<String?> = activeHouseholdIdFlow

    val activeHousehold: StateFlow<Household?> = combine(households, activeHouseholdIdFlow) { list, activeId ->
        activeId?.let { id -> list.firstOrNull { it.id == id } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = null
    )

    private val _householdBusy = MutableStateFlow(false)
    val householdBusy: StateFlow<Boolean> = _householdBusy.asStateFlow()

    private val _householdError = MutableStateFlow<String?>(null)
    val householdError: StateFlow<String?> = _householdError.asStateFlow()

    private fun currentHouseholdId(): String? = activeHousehold.value?.id?.takeIf { it.isNotBlank() }

    val receiptsState: StateFlow<LedgerUiState> = (
        if (isPreviewMode || repository == null) {
            previewReceipts.map<List<Receipt>, LedgerUiState> { LedgerUiState.Success(it) }
        } else {
            activeHouseholdIdFlow.flatMapLatest { hhId ->
                repository.observeReceipts(userId, householdId = hhId)
                    .map<List<Receipt>, LedgerUiState> { LedgerUiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        emit(LedgerUiState.Error(rootError.message ?: "Failed to load receipts."))
                    }
            }
        }
    )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = LedgerUiState.Loading
        )

    val vehicles: StateFlow<List<Vehicle>> = (
        if (isPreviewMode || repository == null) previewVehicles
        else activeHouseholdIdFlow.flatMapLatest { hhId ->
            repository.observeVehicles(userId, householdId = hhId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(TAG, "Failed to observe vehicles", error)
                    emit(emptyList())
                }
        }
    )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val cardProfiles: StateFlow<List<CardProfile>> = (
        if (isPreviewMode || repository == null) previewCards
        else activeHouseholdIdFlow.flatMapLatest { hhId ->
            repository.observeCardProfiles(userId, householdId = hhId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.e(TAG, "Failed to observe cardProfiles", error)
                    emit(emptyList())
                }
        }
    )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val vaultGroups: StateFlow<List<VaultGroup>> = (
        if (isPreviewMode || repository == null) previewGroups
        else repository.observeVaultGroups(userId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.e(TAG, "Failed to observe vaultGroups", error)
                emit(emptyList())
            }
    )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val userPreferences: StateFlow<UserPreferences> = (
        if (isPreviewMode || repository == null) previewPrefs
        else repository.observeUserPreferences(userId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.e(TAG, "Failed to observe userPreferences", error)
                emit(UserPreferences(userId = userId))
            }
    )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences(userId = userId)
        )

    private val _selectedGroupId = MutableStateFlow<String?>(null)
    val selectedGroupId: StateFlow<String?> = _selectedGroupId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ReceiptFilter.ALL)
    val selectedFilter: StateFlow<ReceiptFilter> = _selectedFilter.asStateFlow()

    private val _gasSortMode = MutableStateFlow(GasSortMode.DATE)
    val gasSortMode: StateFlow<GasSortMode> = _gasSortMode.asStateFlow()

    private val _grocerySortMode = MutableStateFlow(GrocerySortMode.DATE)
    val grocerySortMode: StateFlow<GrocerySortMode> = _grocerySortMode.asStateFlow()

    private val _transitSortMode = MutableStateFlow(TransitSortMode.DATE)
    val transitSortMode: StateFlow<TransitSortMode> = _transitSortMode.asStateFlow()

    private val _prescriptionSortMode = MutableStateFlow(PrescriptionSortMode.YEAR)
    val prescriptionSortMode: StateFlow<PrescriptionSortMode> = _prescriptionSortMode.asStateFlow()

    private val _prescriptionSubFilter = MutableStateFlow(PrescriptionSubFilter.ALL)
    val prescriptionSubFilter: StateFlow<PrescriptionSubFilter> = _prescriptionSubFilter.asStateFlow()

    private val _warrantySortMode = MutableStateFlow(WarrantySortMode.EXPIRY)
    val warrantySortMode: StateFlow<WarrantySortMode> = _warrantySortMode.asStateFlow()

    private val _miscSortMode = MutableStateFlow(MiscSortMode.DATE)
    val miscSortMode: StateFlow<MiscSortMode> = _miscSortMode.asStateFlow()

    private val _selectedMiscCategory = MutableStateFlow<String?>(null)
    val selectedMiscCategory: StateFlow<String?> = _selectedMiscCategory.asStateFlow()

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _batchItems = MutableStateFlow<List<BatchReceiptItem>>(emptyList())
    val batchItems: StateFlow<List<BatchReceiptItem>> = _batchItems.asStateFlow()

    private val _isSavingBatch = MutableStateFlow(false)
    val isSavingBatch: StateFlow<Boolean> = _isSavingBatch.asStateFlow()

    private var batchJob: Job? = null

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: ReceiptFilter) {
        _selectedFilter.value = filter
    }

    fun selectGasSortMode(mode: GasSortMode) {
        _gasSortMode.value = mode
    }

    fun selectGrocerySortMode(mode: GrocerySortMode) {
        _grocerySortMode.value = mode
    }

    fun selectTransitSortMode(mode: TransitSortMode) {
        _transitSortMode.value = mode
    }

    fun selectPrescriptionSortMode(mode: PrescriptionSortMode) {
        _prescriptionSortMode.value = mode
    }

    fun selectPrescriptionSubFilter(subFilter: PrescriptionSubFilter) {
        _prescriptionSubFilter.value = subFilter
    }

    fun selectWarrantySortMode(mode: WarrantySortMode) {
        _warrantySortMode.value = mode
    }

    fun selectMiscSortMode(mode: MiscSortMode) {
        _miscSortMode.value = mode
    }

    fun selectMiscCategory(category: String?) {
        _selectedMiscCategory.value = category?.takeIf { it.isNotBlank() }
    }

    fun selectPersonalGroup(groupId: String?) {
        _selectedGroupId.value = groupId
    }

    fun defaultTargetsFor(type: ReceiptType): Set<String> {
        val validHhIds = households.value.map { it.id }.toSet()
        val currentHhId = currentHouseholdId()
        val validGroups = vaultGroups.value.map { it.id }.toSet()
        val configured = userPreferences.value.targetsForType(
            type = type,
            validHouseholdIds = validHhIds,
            fallbackHouseholdId = currentHhId,
            validGroupIds = validGroups
        )
        if (configured.isNotEmpty()) return configured
        return if (currentHhId != null) setOf(householdTargetToken(currentHhId)) else setOf(TARGET_PERSONAL)
    }

    fun resetScanState() {
        _scanState.value = ScanState.Idle
    }

    fun findCardProfile(last4: String): CardProfile? {
        val clean = sanitizeCardLast4(last4)
        if (clean.length != 4) return null
        return cardProfiles.value.firstOrNull { it.cardLast4 == clean }
    }

    private fun enrichWithCardProfile(receipt: Receipt): Receipt {
        val matched = findCardProfile(receipt.cardLast4) ?: return receipt
        return receipt.copy(
            buyerInitials = matched.personInitials,
            buyerName = matched.personName,
            paymentMethod = receipt.paymentMethod.ifBlank { matched.cardLabel }
        )
    }

    fun analyzeReceiptPhoto(
        context: Context,
        imageUri: Uri,
        onExtracted: (Receipt, ByteArray?) -> Unit
    ) {
        if ((isPreviewMode || repository == null) && !ocrService.hasCustomApiKey()) {
            _scanState.value = ScanState.Error(
                message = "AI receipt scanning requires signing in with Google or adding your own Gemini API key in Settings & About.",
                previewUri = imageUri
            )
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            _scanState.value = ScanState.Analyzing(
                previewUri = imageUri,
                label = "Reading receipt with AI OCR…"
            )
            try {
                val compressed = ocrService.compressReceiptImage(appContext, imageUri)
                val extracted = enrichWithCardProfile(ocrService.analyzeReceiptImage(appContext, imageUri))
                    .copy(hasImage = compressed != null)
                _scanState.value = ScanState.Idle
                onExtracted(extracted, compressed)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Receipt OCR timed out", e)
                _scanState.value = ScanState.Error(
                    message = "Receipt analysis timed out. Please try a clearer photo or check your connection.",
                    previewUri = imageUri
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Receipt OCR failed", e)
                _scanState.value = ScanState.Error(
                    message = e.localizedMessage ?: "Failed to analyze receipt photo.",
                    previewUri = imageUri
                )
            }
        }
    }

    fun compressPhotoForEditor(
        context: Context,
        imageUri: Uri,
        onResult: (ByteArray?) -> Unit
    ) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val bytes = ocrService.compressReceiptImage(appContext, imageUri)
            if (bytes == null) {
                _messages.tryEmit("Could not attach photo. Please try a different image.")
            }
            onResult(bytes)
        }
    }

    fun scanExtraPhotoForAppend(
        context: Context,
        imageUri: Uri,
        onResult: (Result<Receipt>) -> Unit
    ) {
        if ((isPreviewMode || repository == null) && !ocrService.hasCustomApiKey()) {
            onResult(
                Result.failure(
                    IllegalStateException("AI OCR requires signing in with Google or adding your Gemini API key in Settings & About.")
                )
            )
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                val extracted = enrichWithCardProfile(ocrService.analyzeReceiptImage(appContext, imageUri))
                onResult(Result.success(extracted))
            } catch (e: TimeoutCancellationException) {
                onResult(Result.failure(IllegalStateException("AI scan timed out. Photo is still attached.")))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Extra photo AI OCR failed", e)
                onResult(Result.failure(e))
            }
        }
    }

    fun selectVault(householdId: String?) {
        hasUserSelectedVault = true
        _selectedVaultId.value = householdId?.takeIf { it.isNotBlank() }
    }

    fun clearHouseholdError() {
        _householdError.value = null
    }

    fun createHousehold(name: String, ownerEmail: String?) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to use Shared Household sync."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.createHousehold(name, ownerEmail)
            _householdBusy.value = false
            res.onSuccess { created ->
                hasUserSelectedVault = true
                _selectedVaultId.value = created.id
                _messages.tryEmit("Shared household \"${created.name}\" created!")
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not create household."
            }
        }
    }

    fun joinHousehold(code: String, userEmail: String?) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to join a Shared Household."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.joinHouseholdByCode(code, userEmail)
            _householdBusy.value = false
            res.onSuccess { (hhId, hhName) ->
                hasUserSelectedVault = true
                _selectedVaultId.value = hhId
                _messages.tryEmit("Joined \"$hhName\" — syncing live!")
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not join household."
            }
        }
    }

    fun regenerateHouseholdInvite(household: Household) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to use Shared Household sync."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.regenerateInviteCode(household.id, household.inviteCode, household.name)
            _householdBusy.value = false
            res.onSuccess {
                _messages.tryEmit("Invite code regenerated for \"${household.name}\"")
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not regenerate invite code."
            }
        }
    }

    fun copyPersonalToHousehold(household: Household, onResult: (String) -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to sync with a Shared Household."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.copyPersonalDataToHousehold(household.id)
            _householdBusy.value = false
            res.onSuccess { count ->
                val msg = if (count == 0) {
                    "Everything from your personal ledger is already in \"${household.name}\"."
                } else {
                    "Synced $count item${if (count == 1) "" else "s"} (with photos) to \"${household.name}\"."
                }
                _messages.tryEmit(msg)
                onResult(msg)
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Failed to copy personal data."
            }
        }
    }

    fun copyHouseholdToPersonal(household: Household, onResult: (String) -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to sync with a Shared Household."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.copyHouseholdDataToPersonal(household.id)
            _householdBusy.value = false
            res.onSuccess { count ->
                val msg = if (count == 0) {
                    "Everything from \"${household.name}\" is already in your Personal Vault."
                } else {
                    "Synced $count item${if (count == 1) "" else "s"} (with photos) to your Personal Vault."
                }
                _messages.tryEmit(msg)
                onResult(msg)
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Failed to copy shared data."
            }
        }
    }

    fun saveVaultGroup(group: VaultGroup, onDone: () -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            val isNew = group.id.isBlank()
            val saved = if (isNew) {
                group.copy(id = "preview_grp_${UUID.randomUUID().toString().take(8)}", userId = "preview")
            } else {
                group
            }
            previewGroups.value = if (isNew) {
                previewGroups.value + saved
            } else {
                previewGroups.value.map { if (it.id == saved.id) saved else it }
            }
            _messages.tryEmit(if (isNew) "Personal group created (preview)" else "Group updated (preview)")
            onDone()
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            val res = repo.saveVaultGroup(group)
            _isSaving.value = false
            res.onSuccess {
                _messages.tryEmit(if (group.id.isBlank()) "Personal group created" else "Group updated")
                onDone()
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not save group."
            }
        }
    }

    fun deleteVaultGroup(groupId: String) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            previewGroups.value = previewGroups.value.filterNot { it.id == groupId }
            previewReceipts.value = previewReceipts.value.map { r ->
                if (groupId in r.groupIds) r.copy(groupIds = r.groupIds.filterNot { it == groupId }) else r
            }
            if (_selectedGroupId.value == groupId) _selectedGroupId.value = null
            _messages.tryEmit("Personal group deleted (preview)")
            return
        }
        viewModelScope.launch {
            val res = repo.deleteVaultGroup(groupId)
            res.onSuccess {
                if (_selectedGroupId.value == groupId) _selectedGroupId.value = null
                _messages.tryEmit("Personal group deleted")
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not delete group."
            }
        }
    }

    fun saveDefaultTargets(
        gasTargets: List<String>,
        groceryTargets: List<String>,
        transitTargets: List<String> = emptyList(),
        prescriptionTargets: List<String> = emptyList(),
        miscTargets: List<String> = emptyList(),
        warrantyTargets: List<String> = emptyList()
    ) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            previewPrefs.value = previewPrefs.value.copy(
                defaultGasTargets = gasTargets,
                defaultGroceryTargets = groceryTargets,
                defaultTransitTargets = transitTargets,
                defaultPrescriptionTargets = prescriptionTargets,
                defaultMiscTargets = miscTargets,
                defaultWarrantyTargets = warrantyTargets
            )
            _messages.tryEmit("Default scan destinations saved (preview)")
            return
        }
        viewModelScope.launch {
            val res = repo.saveUserPreferences(
                defaultGasTargets = gasTargets,
                defaultGroceryTargets = groceryTargets,
                defaultTransitTargets = transitTargets,
                defaultPrescriptionTargets = prescriptionTargets,
                defaultMiscTargets = miscTargets,
                defaultWarrantyTargets = warrantyTargets
            )
            res.onSuccess {
                _messages.tryEmit("Default scan destinations saved")
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not save defaults."
            }
        }
    }

    fun leaveOrDeleteHousehold(household: Household, onDone: () -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            _householdError.value = "Sign in with Google to use Shared Household sync."
            return
        }
        viewModelScope.launch {
            _householdBusy.value = true
            _householdError.value = null
            val res = repo.leaveOrDeleteHousehold(household)
            _householdBusy.value = false
            res.onSuccess {
                if (_selectedVaultId.value == household.id) {
                    hasUserSelectedVault = true
                    _selectedVaultId.value = households.value.firstOrNull { it.id != household.id }?.id
                }
                _messages.tryEmit(if (household.ownerUid == userId) "\"${household.name}\" disbanded" else "Left \"${household.name}\"")
                onDone()
            }.onFailure { err ->
                _householdError.value = err.localizedMessage ?: "Could not update household."
            }
        }
    }

    suspend fun findLinkedVaultTokens(receipt: Receipt): Set<String> {
        val repo = repository
        if (isPreviewMode || repo == null || receipt.id.isBlank()) {
            return if (receipt.id.isBlank()) emptySet() else setOf(TARGET_PERSONAL)
        }
        val allHhIds = households.value.map { it.id }
        val scopes = repo.findVaultsContainingReceipt(receipt, allHhIds).getOrNull() ?: emptySet()
        return scopes.map { hhId ->
            if (hhId == null) TARGET_PERSONAL else householdTargetToken(hhId)
        }.toSet()
    }

    suspend fun loadReceiptImage(receiptId: String): ByteArray? =
        loadReceiptImages(receiptId, 1).firstOrNull()

    suspend fun loadReceiptImages(receiptId: String, imageCount: Int): List<ByteArray> {
        val repo = repository
        if (isPreviewMode || repo == null) return previewImages[receiptId].orEmpty()
        return repo.getReceiptImages(receiptId, imageCount, householdId = currentHouseholdId())
            .getOrDefault(emptyList())
    }

    fun startBatchImport(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        batchJob?.cancel()
        val newItems = uris.take(15).map { BatchReceiptItem(uri = it) }
        _batchItems.value = newItems
        launchBatchWorker(context.applicationContext)
    }

    fun appendBatchPhotos(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val added = uris.take(15).map { BatchReceiptItem(uri = it) }
        _batchItems.value = _batchItems.value + added
        launchBatchWorker(context.applicationContext)
    }

    fun retryBatchItem(context: Context, localId: String) {
        _batchItems.value = _batchItems.value.map { item ->
            if (item.localId == localId) {
                item.copy(status = BatchItemStatus.QUEUED, errorMessage = null)
            } else item
        }
        launchBatchWorker(context.applicationContext)
    }

    fun removeBatchItem(localId: String) {
        _batchItems.value = _batchItems.value.filterNot { it.localId == localId }
    }

    fun clearBatch() {
        batchJob?.cancel()
        batchJob = null
        _batchItems.value = emptyList()
    }

    private fun launchBatchWorker(appContext: Context) {
        if (batchJob?.isActive == true) return
        batchJob = viewModelScope.launch {
            while (true) {
                val next = _batchItems.value.firstOrNull { it.status == BatchItemStatus.QUEUED } ?: break
                _batchItems.value = _batchItems.value.map { item ->
                    if (item.localId == next.localId) item.copy(status = BatchItemStatus.ANALYZING, errorMessage = null)
                    else item
                }
                val compressed = next.imageBytes ?: ocrService.compressReceiptImage(appContext, next.uri)
                if ((isPreviewMode || repository == null) && !ocrService.hasCustomApiKey()) {
                    _batchItems.value = _batchItems.value.map { item ->
                        if (item.localId == next.localId) {
                            item.copy(
                                status = BatchItemStatus.FAILED,
                                imageBytes = compressed,
                                errorMessage = "Sign in or add your Gemini API key in Settings & About for AI OCR."
                            )
                        } else item
                    }
                    continue
                }
                try {
                    val extracted = enrichWithCardProfile(ocrService.analyzeReceiptImage(appContext, next.uri))
                        .copy(hasImage = compressed != null)
                    _batchItems.value = _batchItems.value.map { item ->
                        if (item.localId == next.localId) {
                            item.copy(
                                status = BatchItemStatus.READY,
                                receipt = extracted,
                                imageBytes = compressed,
                                errorMessage = null
                            )
                        } else item
                    }
                } catch (e: TimeoutCancellationException) {
                    Log.e(TAG, "Batch OCR timed out for ${next.localId}", e)
                    _batchItems.value = _batchItems.value.map { item ->
                        if (item.localId == next.localId) {
                            item.copy(
                                status = BatchItemStatus.FAILED,
                                imageBytes = compressed,
                                errorMessage = "Timed out. Tap Retry or enter manually."
                            )
                        } else item
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Batch OCR failed for ${next.localId}", e)
                    _batchItems.value = _batchItems.value.map { item ->
                        if (item.localId == next.localId) {
                            item.copy(
                                status = BatchItemStatus.FAILED,
                                imageBytes = compressed,
                                errorMessage = e.localizedMessage ?: "Failed to read receipt."
                            )
                        } else item
                    }
                }
            }
        }
    }

    fun saveBatchItem(
        localId: String,
        receipt: Receipt,
        updatedPhotos: List<ByteArray>,
        photosChanged: Boolean,
        saveDestination: SaveDestination? = null,
        additionalCopyScopes: Set<String?> = emptySet(),
        onSaved: () -> Unit
    ) {
        val existingItem = _batchItems.value.firstOrNull { it.localId == localId }
        val isNewDoc = receipt.id.isBlank()
        val hhId = currentHouseholdId()
        val allHhIds = households.value.map { it.id }
        val validHhSet = allHhIds.toSet()
        val dest = saveDestination ?: resolveSaveDestination(
            defaultTargetsFor(receipt.parsedType),
            validHouseholdIds = validHhSet,
            activeHouseholdId = hhId
        )
        val effectivePhotos: List<ByteArray> = when {
            photosChanged -> updatedPhotos.take(MAX_RECEIPT_PHOTOS)
            updatedPhotos.isNotEmpty() -> updatedPhotos.take(MAX_RECEIPT_PHOTOS)
            existingItem?.imageBytes != null -> listOf(existingItem.imageBytes)
            else -> emptyList()
        }
        val repo = repository
        if (isPreviewMode || repo == null) {
            val docId = if (isNewDoc) "preview_rcpt_${UUID.randomUUID().toString().take(8)}" else receipt.id
            if (photosChanged || effectivePhotos.isNotEmpty()) {
                if (effectivePhotos.isEmpty()) previewImages.remove(docId)
                else previewImages[docId] = effectivePhotos
            }
            val savedCount = previewImages[docId]?.size ?: receipt.effectiveImageCount
            val savedReceipt = receipt.copy(
                id = docId,
                userId = "preview",
                groupIds = dest.personalGroupIds,
                hasImage = savedCount > 0,
                imageCount = savedCount
            )
            previewReceipts.value = if (isNewDoc) {
                listOf(savedReceipt) + previewReceipts.value
            } else {
                previewReceipts.value.map { if (it.id == docId) savedReceipt else it }
            }
            _batchItems.value = _batchItems.value.map { item ->
                if (item.localId == localId) {
                    item.copy(
                        status = BatchItemStatus.SAVED,
                        receipt = savedReceipt,
                        imageBytes = effectivePhotos.firstOrNull(),
                        errorMessage = null
                    )
                } else item
            }
            _messages.tryEmit(if (isNewDoc) "Saved to Preview Mode (local only)" else "Updated in Preview Mode")
            onSaved()
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            var syncedSiblings = 0
            val result: Result<String> = if (isNewDoc) {
                repo.addReceiptToDestinations(
                    receipt = receipt,
                    imageBytesList = effectivePhotos,
                    destination = dest,
                    sourceVehicleScopeHouseholdId = hhId
                )
            } else {
                val updatedReceipt = if (hhId == null) receipt.copy(groupIds = dest.personalGroupIds) else receipt
                val updateRes = repo.updateReceipt(
                    receipt = updatedReceipt,
                    updatedPhotos = if (photosChanged) effectivePhotos else null,
                    photosChanged = photosChanged,
                    householdId = hhId,
                    allHouseholdIds = allHhIds
                )
                syncedSiblings = updateRes.getOrNull() ?: 0
                if (updateRes.isSuccess && additionalCopyScopes.isNotEmpty()) {
                    val receiptForCopy = updatedReceipt.copy(
                        hasImage = effectivePhotos.isNotEmpty() || (!photosChanged && updatedReceipt.hasImage),
                        imageCount = if (photosChanged) effectivePhotos.size else maxOf(effectivePhotos.size, updatedReceipt.effectiveImageCount)
                    )
                    for (targetHh in additionalCopyScopes.filter { it != hhId }) {
                        repo.copyExistingReceiptToScope(
                            receipt = receiptForCopy,
                            imageBytes = effectivePhotos.firstOrNull(),
                            targetHouseholdId = targetHh,
                            sourceHouseholdId = hhId,
                            personalGroupIds = if (targetHh == null && dest.personalGroupIds.isNotEmpty()) dest.personalGroupIds else null
                        )
                    }
                }
                updateRes.map { receipt.id }
            }
            _isSaving.value = false
            result.onSuccess { docId ->
                val finalCount = if (photosChanged) effectivePhotos.size else maxOf(effectivePhotos.size, receipt.effectiveImageCount)
                val savedReceipt = receipt.copy(
                    id = docId,
                    hasImage = finalCount > 0,
                    imageCount = finalCount
                )
                _batchItems.value = _batchItems.value.map { item ->
                    if (item.localId == localId) {
                        item.copy(
                            status = BatchItemStatus.SAVED,
                            receipt = savedReceipt,
                            imageBytes = effectivePhotos.firstOrNull(),
                            errorMessage = null
                        )
                    } else item
                }
                val msg = when {
                    isNewDoc -> describeSaveResult(dest)
                    syncedSiblings > 0 -> "Updated & auto-synced across ${syncedSiblings + 1} vaults"
                    else -> "Batch receipt updated"
                }
                _messages.tryEmit(msg)
                onSaved()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save receipt")
            }
        }
    }

    fun saveAllReadyBatchItems() {
        val ready = _batchItems.value.filter {
            it.status == BatchItemStatus.READY &&
                it.receipt != null &&
                it.receipt.merchantName.isNotBlank() &&
                it.receipt.total > 0.0
        }
        if (ready.isEmpty()) return
        val hhId = currentHouseholdId()
        val allHhIds = households.value.map { it.id }
        val validHhSet = allHhIds.toSet()
        val repo = repository
        if (isPreviewMode || repo == null) {
            var saved = 0
            for (item in ready) {
                val rec = item.receipt ?: continue
                val dest = resolveSaveDestination(
                    defaultTargetsFor(rec.parsedType),
                    validHouseholdIds = emptySet(),
                    activeHouseholdId = null
                )
                val docId = if (rec.id.isBlank()) "preview_rcpt_${UUID.randomUUID().toString().take(8)}" else rec.id
                if (item.imageBytes != null) previewImages[docId] = listOf(item.imageBytes)
                val savedCount = if (item.imageBytes != null) 1 else rec.effectiveImageCount
                val savedRec = rec.copy(
                    id = docId,
                    userId = "preview",
                    groupIds = dest.personalGroupIds,
                    hasImage = savedCount > 0,
                    imageCount = savedCount
                )
                previewReceipts.value = if (rec.id.isBlank()) {
                    listOf(savedRec) + previewReceipts.value
                } else {
                    previewReceipts.value.map { if (it.id == docId) savedRec else it }
                }
                _batchItems.value = _batchItems.value.map { cur ->
                    if (cur.localId == item.localId) cur.copy(status = BatchItemStatus.SAVED, receipt = savedRec) else cur
                }
                saved++
            }
            _messages.tryEmit("Saved $saved receipt${if (saved == 1) "" else "s"} in Preview Mode")
            return
        }
        viewModelScope.launch {
            _isSavingBatch.value = true
            var saved = 0
            var failed = 0
            for (item in ready) {
                val rec = item.receipt ?: continue
                val dest = resolveSaveDestination(
                    defaultTargetsFor(rec.parsedType),
                    validHouseholdIds = validHhSet,
                    activeHouseholdId = hhId
                )
                val photos = listOfNotNull(item.imageBytes)
                val res = if (rec.id.isBlank()) {
                    repo.addReceiptToDestinations(
                        receipt = rec,
                        imageBytesList = photos,
                        destination = dest,
                        sourceVehicleScopeHouseholdId = hhId
                    )
                } else {
                    repo.updateReceipt(
                        receipt = rec,
                        updatedPhotos = photos.takeIf { it.isNotEmpty() },
                        photosChanged = photos.isNotEmpty(),
                        householdId = hhId,
                        allHouseholdIds = allHhIds
                    ).map { rec.id }
                }
                res.onSuccess { docId ->
                    saved++
                    val savedCount = if (photos.isNotEmpty()) photos.size else rec.effectiveImageCount
                    _batchItems.value = _batchItems.value.map { cur ->
                        if (cur.localId == item.localId) {
                            cur.copy(
                                status = BatchItemStatus.SAVED,
                                receipt = rec.copy(id = docId, hasImage = savedCount > 0, imageCount = savedCount)
                            )
                        } else cur
                    }
                }.onFailure {
                    failed++
                }
            }
            _isSavingBatch.value = false
            val msg = if (failed == 0) {
                "Saved $saved receipt${if (saved == 1) "" else "s"} using your default destinations"
            } else {
                "Saved $saved, $failed failed — please retry"
            }
            _messages.tryEmit(msg)
        }
    }

    private fun describeSaveResult(dest: SaveDestination): String {
        val hhCount = dest.householdIds.size
        return when {
            hhCount > 0 && dest.saveToPersonal -> "Saved to Personal & $hhCount household${if (hhCount == 1) "" else "s"}"
            hhCount > 1 -> "Saved to $hhCount Shared Households"
            hhCount == 1 -> {
                val name = households.value.firstOrNull { it.id == dest.householdIds.first() }?.name
                if (!name.isNullOrBlank()) "Saved to \"$name\"" else "Saved to Shared Household"
            }
            dest.personalGroupIds.isNotEmpty() -> "Saved to Personal (${dest.personalGroupIds.size} group${if (dest.personalGroupIds.size == 1) "" else "s"})"
            else -> "Saved to Personal Vault"
        }
    }

    fun analyzeReceiptText(
        rawText: String,
        onExtracted: (Receipt) -> Unit
    ) {
        if (rawText.isBlank()) {
            _scanState.value = ScanState.Error("Please paste some receipt text first.", null)
            return
        }
        if ((isPreviewMode || repository == null) && !ocrService.hasCustomApiKey()) {
            _scanState.value = ScanState.Error(
                message = "AI text parsing requires signing in with Google or adding your own Gemini API key in Settings & About.",
                previewUri = null
            )
            return
        }
        viewModelScope.launch {
            _scanState.value = ScanState.Analyzing(
                previewUri = null,
                label = "Extracting receipt fields…"
            )
            try {
                val extracted = enrichWithCardProfile(ocrService.analyzeReceiptText(rawText))
                _scanState.value = ScanState.Idle
                onExtracted(extracted)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Text receipt parsing timed out", e)
                _scanState.value = ScanState.Error(
                    message = "Analysis timed out. Please try again.",
                    previewUri = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text receipt parsing failed", e)
                _scanState.value = ScanState.Error(
                    message = e.localizedMessage ?: "Failed to parse receipt text.",
                    previewUri = null
                )
            }
        }
    }

    fun saveReceipt(
        receipt: Receipt,
        isNew: Boolean,
        updatedPhotos: List<ByteArray> = emptyList(),
        photosChanged: Boolean = false,
        saveDestination: SaveDestination? = null,
        additionalCopyScopes: Set<String?> = emptySet(),
        onSaved: () -> Unit
    ) {
        val hhId = currentHouseholdId()
        val allHhIds = households.value.map { it.id }
        val validHhSet = allHhIds.toSet()
        val dest = saveDestination ?: resolveSaveDestination(
            defaultTargetsFor(receipt.parsedType),
            validHouseholdIds = validHhSet,
            activeHouseholdId = hhId
        )
        val cleanPhotos = updatedPhotos.take(MAX_RECEIPT_PHOTOS)
        val repo = repository
        if (isPreviewMode || repo == null) {
            val isNewDoc = isNew || receipt.id.isBlank()
            val docId = if (isNewDoc) "preview_rcpt_${UUID.randomUUID().toString().take(8)}" else receipt.id
            if (photosChanged || isNewDoc) {
                if (cleanPhotos.isEmpty()) previewImages.remove(docId)
                else previewImages[docId] = cleanPhotos
            }
            val savedCount = previewImages[docId]?.size ?: receipt.effectiveImageCount
            val savedReceipt = receipt.copy(
                id = docId,
                userId = "preview",
                groupIds = dest.personalGroupIds,
                hasImage = savedCount > 0,
                imageCount = savedCount
            )
            previewReceipts.value = if (isNewDoc) {
                listOf(savedReceipt) + previewReceipts.value
            } else {
                previewReceipts.value.map { if (it.id == docId) savedReceipt else it }
            }
            _messages.tryEmit(if (isNewDoc) "Saved locally (Preview Mode)" else "Updated locally (Preview Mode)")
            onSaved()
            return
        }
        viewModelScope.launch {
            _isSaving.value = true
            var syncedSiblings = 0
            var copiedExtraCount = 0
            val result: Result<Unit> = if (isNew || receipt.id.isBlank()) {
                repo.addReceiptToDestinations(
                    receipt = receipt,
                    imageBytesList = cleanPhotos,
                    destination = dest,
                    sourceVehicleScopeHouseholdId = hhId
                ).map { Unit }
            } else {
                val updatedReceipt = if (hhId == null) {
                    receipt.copy(groupIds = dest.personalGroupIds)
                } else {
                    receipt
                }
                val updateRes = repo.updateReceipt(
                    receipt = updatedReceipt,
                    updatedPhotos = if (photosChanged) cleanPhotos else null,
                    photosChanged = photosChanged,
                    householdId = hhId,
                    allHouseholdIds = allHhIds
                )
                syncedSiblings = updateRes.getOrNull() ?: 0
                if (updateRes.isSuccess && additionalCopyScopes.isNotEmpty()) {
                    val savedCount = if (photosChanged) cleanPhotos.size else maxOf(cleanPhotos.size, updatedReceipt.effectiveImageCount)
                    val receiptForCopy = updatedReceipt.copy(
                        hasImage = savedCount > 0,
                        imageCount = savedCount
                    )
                    for (targetHhId in additionalCopyScopes.filter { it != hhId }) {
                        val copyRes = repo.copyExistingReceiptToScope(
                            receipt = receiptForCopy,
                            imageBytes = null,
                            targetHouseholdId = targetHhId,
                            sourceHouseholdId = hhId,
                            personalGroupIds = if (targetHhId == null && dest.personalGroupIds.isNotEmpty()) dest.personalGroupIds else null
                        )
                        if (copyRes.isSuccess) copiedExtraCount++
                    }
                }
                updateRes.map { Unit }
            }
            _isSaving.value = false
            result.onSuccess {
                val totalSyncedOther = syncedSiblings + copiedExtraCount
                val msg = when {
                    isNew -> describeSaveResult(dest)
                    totalSyncedOther > 0 -> "Updated & synced across ${totalSyncedOther + 1} vaults"
                    else -> "Receipt updated"
                }
                _messages.tryEmit(msg)
                onSaved()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save receipt")
            }
        }
    }

    fun deleteReceipt(receiptId: String, onDeleted: () -> Unit) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            previewImages.remove(receiptId)
            previewReceipts.value = previewReceipts.value.filterNot { it.id == receiptId }
            _messages.tryEmit("Receipt deleted (preview)")
            onDeleted()
            return
        }
        val hhId = currentHouseholdId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repo.deleteReceipt(receiptId, householdId = hhId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit("Receipt deleted")
                onDeleted()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not delete receipt")
            }
        }
    }

    fun saveVehicle(vehicle: Vehicle, onDone: () -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            val isNew = vehicle.id.isBlank()
            val saved = if (isNew) {
                vehicle.copy(id = "preview_veh_${UUID.randomUUID().toString().take(8)}", userId = "preview")
            } else vehicle
            previewVehicles.value = if (isNew) {
                previewVehicles.value + saved
            } else {
                previewVehicles.value.map { if (it.id == saved.id) saved else it }
            }
            _messages.tryEmit(if (isNew) "Vehicle added (preview)" else "Vehicle updated (preview)")
            onDone()
            return
        }
        val hhId = currentHouseholdId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repo.saveVehicle(vehicle, householdId = hhId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (vehicle.id.isBlank()) "Vehicle added to Garage" else "Vehicle updated")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save vehicle")
            }
        }
    }

    fun deleteVehicle(vehicleId: String) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            previewVehicles.value = previewVehicles.value.filterNot { it.id == vehicleId }
            _messages.tryEmit("Vehicle removed (preview)")
            return
        }
        val hhId = currentHouseholdId()
        viewModelScope.launch {
            val result = repo.deleteVehicle(vehicleId, householdId = hhId)
            result.onSuccess {
                _messages.tryEmit("Vehicle removed from Garage")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not delete vehicle")
            }
        }
    }

    fun saveCardProfile(card: CardProfile, onDone: () -> Unit = {}) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            val isNew = card.id.isBlank()
            val saved = if (isNew) {
                card.copy(id = "preview_card_${UUID.randomUUID().toString().take(8)}", userId = "preview")
            } else card
            previewCards.value = if (isNew) {
                previewCards.value + saved
            } else {
                previewCards.value.map { if (it.id == saved.id) saved else it }
            }
            _messages.tryEmit(if (isNew) "Card saved (preview)" else "Card updated (preview)")
            onDone()
            return
        }
        val hhId = currentHouseholdId()
        viewModelScope.launch {
            _isSaving.value = true
            val result = repo.saveCardProfile(card, householdId = hhId)
            _isSaving.value = false
            result.onSuccess {
                _messages.tryEmit(if (card.id.isBlank()) "Card & person saved" else "Card updated")
                onDone()
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not save card")
            }
        }
    }

    fun deleteCardProfile(cardId: String) {
        val repo = repository
        if (isPreviewMode || repo == null) {
            previewCards.value = previewCards.value.filterNot { it.id == cardId }
            _messages.tryEmit("Card removed (preview)")
            return
        }
        val hhId = currentHouseholdId()
        viewModelScope.launch {
            val result = repo.deleteCardProfile(cardId, householdId = hhId)
            result.onSuccess {
                _messages.tryEmit("Card removed")
            }.onFailure { err ->
                _messages.tryEmit(err.localizedMessage ?: "Could not delete card")
            }
        }
    }

    fun emitMessage(text: String) {
        _messages.tryEmit(text)
    }

    fun filterAndSortReceipts(
        all: List<Receipt>,
        filter: ReceiptFilter,
        query: String,
        gasSort: GasSortMode,
        grocerySort: GrocerySortMode,
        groupFilterId: String? = null,
        transitSort: TransitSortMode = TransitSortMode.DATE,
        prescriptionSort: PrescriptionSortMode = PrescriptionSortMode.YEAR,
        prescriptionSubFilter: PrescriptionSubFilter = PrescriptionSubFilter.ALL,
        warrantySort: WarrantySortMode = WarrantySortMode.EXPIRY,
        miscSort: MiscSortMode = MiscSortMode.DATE,
        miscCategoryFilter: String? = null
    ): List<Receipt> {
        val q = query.trim().lowercase()
        val filtered = all.filter { r ->
            val groupOk = groupFilterId.isNullOrBlank() || groupFilterId in r.groupIds
            val typeOk = when (filter) {
                ReceiptFilter.ALL -> true
                ReceiptFilter.GAS -> r.parsedType == ReceiptType.GAS
                ReceiptFilter.GROCERY -> r.parsedType == ReceiptType.GROCERY
                ReceiptFilter.TRANSIT -> r.parsedType == ReceiptType.TRANSIT
                ReceiptFilter.PRESCRIPTION -> r.parsedType == ReceiptType.PRESCRIPTION
                ReceiptFilter.WARRANTY -> r.parsedType == ReceiptType.WARRANTY
                ReceiptFilter.MISC -> r.parsedType == ReceiptType.MISC
            }
            val rxSubOk = filter != ReceiptFilter.PRESCRIPTION || when (prescriptionSubFilter) {
                PrescriptionSubFilter.ALL -> true
                PrescriptionSubFilter.PHARMACY -> r.parsedPrescriptionCategory == PrescriptionCategory.PHARMACY
                PrescriptionSubFilter.EYE_CARE -> r.parsedPrescriptionCategory == PrescriptionCategory.EYE_CARE
            }
            val miscCatOk = filter != ReceiptFilter.MISC ||
                miscCategoryFilter.isNullOrBlank() ||
                r.customCategory.trim().equals(miscCategoryFilter.trim(), ignoreCase = true)
            val queryOk = q.isEmpty() ||
                r.merchantName.lowercase().contains(q) ||
                r.purchaseDate.contains(q) ||
                r.notes.lowercase().contains(q) ||
                r.customCategory.lowercase().contains(q) ||
                r.prescriptionCategory.lowercase().contains(q) ||
                r.warrantyProduct.lowercase().contains(q) ||
                r.warrantySerial.lowercase().contains(q) ||
                r.fuelGrade.lowercase().contains(q) ||
                r.region.lowercase().contains(q) ||
                r.provinceState.lowercase().contains(q) ||
                r.country.lowercase().contains(q) ||
                r.vehicleName.lowercase().contains(q) ||
                r.buyerInitials.lowercase().contains(q) ||
                r.buyerName.lowercase().contains(q) ||
                r.cardLast4.contains(q) ||
                r.season.label.lowercase().contains(q) ||
                r.lineItems.any { it.name.lowercase().contains(q) }
            groupOk && typeOk && rxSubOk && miscCatOk && queryOk
        }

        return when (filter) {
            ReceiptFilter.ALL -> filtered.sortedByDescending { it.purchaseDate }
            ReceiptFilter.GAS -> when (gasSort) {
                GasSortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                GasSortMode.PRICE_LOW -> filtered.sortedBy {
                    val p = it.normalizedPricePerLiter
                    if (p <= 0.0) Double.MAX_VALUE else p
                }
                GasSortMode.PRICE_HIGH -> filtered.sortedByDescending { it.normalizedPricePerLiter }
                GasSortMode.REGION -> filtered.sortedWith(
                    compareBy<Receipt> { it.region.ifBlank { "zzz" }.lowercase() }
                        .thenBy { it.normalizedPricePerLiter }
                )
                GasSortMode.PROVINCE_STATE -> filtered.sortedWith(
                    compareBy<Receipt> { it.provinceState.ifBlank { "zzz" }.lowercase() }
                        .thenBy { it.normalizedPricePerLiter }
                )
                GasSortMode.COUNTRY -> filtered.sortedWith(
                    compareBy<Receipt> { it.country.ifBlank { "zzz" }.lowercase() }
                        .thenBy { it.normalizedPricePerLiter }
                )
            }
            ReceiptFilter.GROCERY -> when (grocerySort) {
                GrocerySortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                GrocerySortMode.YEAR -> filtered.sortedWith(
                    compareByDescending<Receipt> { it.yearString }.thenByDescending { it.purchaseDate }
                )
                GrocerySortMode.MONTH -> filtered.sortedWith(
                    compareByDescending<Receipt> { it.yearMonthString }.thenByDescending { it.purchaseDate }
                )
                GrocerySortMode.SEASON -> filtered.sortedWith(
                    compareBy<Receipt> { it.season.ordinal }.thenByDescending { it.purchaseDate }
                )
                GrocerySortMode.STORE -> filtered.sortedWith(
                    compareBy<Receipt> { it.merchantName.lowercase() }.thenByDescending { it.purchaseDate }
                )
                GrocerySortMode.REGION -> filtered.sortedWith(
                    compareBy<Receipt> { it.region.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
                GrocerySortMode.BUYER -> filtered.sortedWith(
                    compareBy<Receipt> { it.buyerInitials.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
            }
            ReceiptFilter.TRANSIT -> when (transitSort) {
                TransitSortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                TransitSortMode.OPERATOR -> filtered.sortedWith(
                    compareBy<Receipt> { it.merchantName.lowercase() }.thenByDescending { it.purchaseDate }
                )
                TransitSortMode.REGION -> filtered.sortedWith(
                    compareBy<Receipt> { it.region.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
                TransitSortMode.BUYER -> filtered.sortedWith(
                    compareBy<Receipt> { it.buyerInitials.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
            }
            ReceiptFilter.PRESCRIPTION -> when (prescriptionSort) {
                PrescriptionSortMode.YEAR -> filtered.sortedWith(
                    compareByDescending<Receipt> { it.yearString }.thenByDescending { it.purchaseDate }
                )
                PrescriptionSortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                PrescriptionSortMode.PHARMACY -> filtered.sortedWith(
                    compareBy<Receipt> { it.merchantName.lowercase() }.thenByDescending { it.purchaseDate }
                )
                PrescriptionSortMode.BUYER -> filtered.sortedWith(
                    compareBy<Receipt> { it.buyerInitials.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
            }
            ReceiptFilter.WARRANTY -> when (warrantySort) {
                WarrantySortMode.EXPIRY -> filtered.sortedWith(
                    compareBy<Receipt> {
                        when (evaluateWarrantyStatus(it)) {
                            WarrantyStatus.EXPIRING_SOON -> 0
                            WarrantyStatus.ACTIVE -> 1
                            WarrantyStatus.LIFETIME -> 2
                            WarrantyStatus.EXPIRED -> 3
                        }
                    }.thenBy { r ->
                        if (r.warrantyLifetime) "9999-12-31"
                        else r.warrantyExpiryDate.ifBlank {
                            computeWarrantyExpiryDate(r.purchaseDate, r.warrantyMonths).ifBlank { "9999-12-30" }
                        }
                    }
                )
                WarrantySortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                WarrantySortMode.MERCHANT -> filtered.sortedWith(
                    compareBy<Receipt> { it.warrantyProduct.ifBlank { it.merchantName }.lowercase() }
                        .thenByDescending { it.purchaseDate }
                )
                WarrantySortMode.BUYER -> filtered.sortedWith(
                    compareBy<Receipt> { it.buyerInitials.ifBlank { "zzz" }.lowercase() }
                        .thenByDescending { it.purchaseDate }
                )
            }
            ReceiptFilter.MISC -> when (miscSort) {
                MiscSortMode.DATE -> filtered.sortedByDescending { it.purchaseDate }
                MiscSortMode.CATEGORY -> filtered.sortedWith(
                    compareBy<Receipt> { it.customCategory.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
                MiscSortMode.YEAR -> filtered.sortedWith(
                    compareByDescending<Receipt> { it.yearString }.thenByDescending { it.purchaseDate }
                )
                MiscSortMode.MERCHANT -> filtered.sortedWith(
                    compareBy<Receipt> { it.merchantName.lowercase() }.thenByDescending { it.purchaseDate }
                )
                MiscSortMode.BUYER -> filtered.sortedWith(
                    compareBy<Receipt> { it.buyerInitials.ifBlank { "zzz" }.lowercase() }.thenByDescending { it.purchaseDate }
                )
            }
        }
    }
}
