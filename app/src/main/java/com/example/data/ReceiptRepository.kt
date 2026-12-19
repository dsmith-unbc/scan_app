package com.example.data

import android.content.Context
import android.util.Base64
import android.util.LruCache
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale
import kotlin.math.abs

class ReceiptRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private val imageCache = object : LruCache<String, ByteArray>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ByteArray): Int = value.size.coerceAtLeast(1)
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to access your ledger.")
        }
        return uid
    }

    private fun scopeDoc(uid: String, householdId: String?): DocumentReference =
        if (!householdId.isNullOrBlank()) db.collection("households").document(householdId)
        else db.collection("users").document(uid)

    private fun scopePath(uid: String, householdId: String?): String =
        if (!householdId.isNullOrBlank()) "households/$householdId" else "users/$uid"

    private fun cacheKey(uid: String, householdId: String?, receiptId: String): String =
        "${scopePath(uid, householdId)}/$receiptId"

    // ---------------- Shared Households ----------------

    fun observeHouseholds(uid: String): Flow<List<Household>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "households"
        emitAll(
            db.collection("households")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Household::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase(Locale.US) }
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun createHousehold(name: String, ownerEmail: String?): Result<Household> {
        var docPath = "households"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().ifBlank { "Our Household" }.take(80)
            val label = ownerEmail?.trim()?.ifBlank { "Owner" } ?: "Owner"
            val householdRef = db.collection("households").document()
            val inviteCode = generateInviteCode(8)
            val inviteRef = db.collection("householdInvites").document(inviteCode)
            docPath = householdRef.path

            val batch = db.batch()
            batch.set(
                householdRef,
                mapOf(
                    "name" to cleanName,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "memberEmails" to listOf(label),
                    "inviteCode" to inviteCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "householdId" to householdRef.id,
                    "householdName" to cleanName,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(
                Household(
                    id = householdRef.id,
                    name = cleanName,
                    ownerUid = uid,
                    memberUids = listOf(uid),
                    memberEmails = listOf(label),
                    inviteCode = inviteCode
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinHouseholdByCode(rawCode: String, userEmail: String?): Result<Pair<String, String>> {
        val code = rawCode.trim().uppercase(Locale.US)
        if (!code.matches(Regex("^[A-Z0-9]{8}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 8-character invite code."))
        }
        var docPath = "householdInvites/$code"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("householdInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code not found or expired."))
            }
            val householdId = inviteSnap.getString("householdId")
                ?: return Result.failure(IllegalStateException("Invite code is missing household info."))
            val householdName = inviteSnap.getString("householdName") ?: "Shared Household"
            val label = userEmail?.trim()?.ifBlank { "Member" } ?: "Member"
            val hhRef = db.collection("households").document(householdId)
            docPath = hhRef.path
            hhRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberEmails" to FieldValue.arrayUnion(label),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(householdId to householdName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(householdId: String, oldCode: String, householdName: String): Result<String> {
        var docPath = "households/$householdId"
        return try {
            val uid = requireUserId()
            require(householdId.isNotBlank()) { "Household ID is missing." }
            val newCode = generateInviteCode(8)
            val hhRef = db.collection("households").document(householdId)
            val newInviteRef = db.collection("householdInvites").document(newCode)
            val batch = db.batch()
            batch.set(
                newInviteRef,
                mapOf(
                    "householdId" to householdId,
                    "householdName" to householdName.trim().ifBlank { "Shared Household" }.take(80),
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                hhRef,
                mapOf(
                    "inviteCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (oldCode.matches(Regex("^[A-Z0-9]{8}$"))) {
                batch.delete(db.collection("householdInvites").document(oldCode))
            }
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveOrDeleteHousehold(household: Household): Result<Unit> {
        var docPath = "households/${household.id}"
        return try {
            val uid = requireUserId()
            val hhRef = db.collection("households").document(household.id)
            if (household.ownerUid == uid) {
                val batch = db.batch()
                batch.delete(hhRef)
                if (household.inviteCode.matches(Regex("^[A-Z0-9]{8}$"))) {
                    batch.delete(db.collection("householdInvites").document(household.inviteCode))
                }
                batch.commit().await()
            } else {
                val snap = hhRef.get().await()
                val curUids = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val curEmails = (snap.get("memberEmails") as? List<*>)?.filterIsInstance<String>().orEmpty()
                val idx = curUids.indexOf(uid)
                val newUids = curUids.filterNot { it == uid }
                val newEmails = if (idx in curEmails.indices && curEmails.size == curUids.size) {
                    curEmails.filterIndexed { i, _ -> i != idx }
                } else {
                    curEmails.take(newUids.size.coerceAtLeast(1))
                }
                hhRef.update(
                    mapOf(
                        "memberUids" to newUids,
                        "memberEmails" to newEmails,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun copyPersonalDataToHousehold(householdId: String): Result<Int> {
        var docPath = "households/$householdId"
        return try {
            val uid = requireUserId()
            require(householdId.isNotBlank()) { "Household ID is missing." }
            val personal = db.collection("users").document(uid)
            val shared = db.collection("households").document(householdId)
            var copiedCount = 0

            // Vehicles (preserve IDs so gas receipts stay linked)
            val vehicles = personal.collection("vehicles").get().await()
                .toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (v in vehicles) {
                if (v.id.isBlank()) continue
                val target = shared.collection("vehicles").document(v.id)
                if (!target.get().await().exists()) {
                    target.set(v.toCreateMap(uid)).await()
                    copiedCount++
                }
            }

            // Card profiles (preserve IDs)
            val cards = personal.collection("cardProfiles").get().await()
                .toObjects(CardProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (c in cards) {
                if (c.id.isBlank()) continue
                val target = shared.collection("cardProfiles").document(c.id)
                if (!target.get().await().exists()) {
                    target.set(c.toCreateMap(uid)).await()
                    copiedCount++
                }
            }

            // Receipts + their compressed photo copies (preserve IDs & avoid duplicates)
            val receipts = personal.collection("receipts").get().await()
                .toObjects(Receipt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (r in receipts) {
                if (r.id.isBlank()) continue
                val existingSnap = resolveTargetReceiptDoc(shared, r)
                val targetId = existingSnap?.id ?: r.id
                val target = shared.collection("receipts").document(targetId)
                if (existingSnap == null) {
                    val slotCount = r.effectiveImageCount
                    target.set(r.copy(groupIds = emptyList(), imageCount = slotCount, hasImage = slotCount > 0).toCreateMap(uid)).await()
                    if (slotCount > 0) {
                        copyReceiptImagesBetweenScopes(uid, personal, r.id, shared, targetId, slotCount)
                    }
                    copiedCount++
                } else {
                    val existingImgCount = (existingSnap.getLong("imageCount")?.toInt() ?: if (existingSnap.getBoolean("hasImage") == true) 1 else 0)
                    val srcImgCount = r.effectiveImageCount
                    if (srcImgCount > existingImgCount) {
                        val copiedSlots = copyReceiptImagesBetweenScopes(uid, personal, r.id, shared, targetId, srcImgCount)
                        if (copiedSlots > 0) {
                            target.update(
                                mapOf(
                                    "hasImage" to true,
                                    "imageCount" to copiedSlots,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            copiedCount++
                        }
                    }
                }
            }

            Result.success(copiedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun copyHouseholdDataToPersonal(householdId: String): Result<Int> {
        var docPath = "households/$householdId"
        return try {
            val uid = requireUserId()
            require(householdId.isNotBlank()) { "Household ID is missing." }
            val shared = db.collection("households").document(householdId)
            val personal = db.collection("users").document(uid)
            docPath = personal.path
            var copiedCount = 0

            // Vehicles (preserve IDs so gas receipts stay linked)
            val vehicles = shared.collection("vehicles").get().await()
                .toObjects(Vehicle::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (v in vehicles) {
                if (v.id.isBlank()) continue
                val target = personal.collection("vehicles").document(v.id)
                if (!target.get().await().exists()) {
                    target.set(v.toCreateMap(uid)).await()
                    copiedCount++
                }
            }

            // Card profiles (preserve IDs)
            val cards = shared.collection("cardProfiles").get().await()
                .toObjects(CardProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (c in cards) {
                if (c.id.isBlank()) continue
                val target = personal.collection("cardProfiles").document(c.id)
                if (!target.get().await().exists()) {
                    target.set(c.toCreateMap(uid)).await()
                    copiedCount++
                }
            }

            // Receipts + their compressed photo copies (preserve IDs & avoid duplicates)
            val receipts = shared.collection("receipts").get().await()
                .toObjects(Receipt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (r in receipts) {
                if (r.id.isBlank()) continue
                val existingSnap = resolveTargetReceiptDoc(personal, r)
                val targetId = existingSnap?.id ?: r.id
                val target = personal.collection("receipts").document(targetId)
                if (existingSnap == null) {
                    val slotCount = r.effectiveImageCount
                    target.set(r.copy(groupIds = emptyList(), imageCount = slotCount, hasImage = slotCount > 0).toCreateMap(uid)).await()
                    if (slotCount > 0) {
                        copyReceiptImagesBetweenScopes(uid, shared, r.id, personal, targetId, slotCount)
                    }
                    copiedCount++
                } else {
                    val existingImgCount = (existingSnap.getLong("imageCount")?.toInt() ?: if (existingSnap.getBoolean("hasImage") == true) 1 else 0)
                    val srcImgCount = r.effectiveImageCount
                    if (srcImgCount > existingImgCount) {
                        val copiedSlots = copyReceiptImagesBetweenScopes(uid, shared, r.id, personal, targetId, srcImgCount)
                        if (copiedSlots > 0) {
                            target.update(
                                mapOf(
                                    "hasImage" to true,
                                    "imageCount" to copiedSlots,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            copiedCount++
                        }
                    }
                }
            }

            Result.success(copiedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Personal Vault Groups ----------------

    fun observeVaultGroups(uid: String): Flow<List<VaultGroup>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "users/$uid/vaultGroups"
        emitAll(
            db.collection("users").document(uid).collection("vaultGroups")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VaultGroup::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase(Locale.US) }
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun saveVaultGroup(group: VaultGroup): Result<String> {
        val isNew = group.id.isBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultGroups/${group.id}"
        return try {
            val uid = requireUserId()
            require(group.name.isNotBlank()) { "Group name is required." }
            val col = db.collection("users").document(uid).collection("vaultGroups")
            val docRef = if (isNew) col.document() else col.document(group.id)
            docPath = docRef.path
            if (isNew) {
                docRef.set(group.toCreateMap(uid)).await()
            } else {
                docRef.update(group.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultGroup(groupId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/vaultGroups/$groupId"
        return try {
            val uid = requireUserId()
            require(groupId.isNotBlank()) { "Group ID is missing." }
            val docRef = db.collection("users").document(uid).collection("vaultGroups").document(groupId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Default Save Preferences ----------------

    fun observeUserPreferences(uid: String): Flow<UserPreferences> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "users/$uid/settings/preferences"
        emitAll(
            db.collection("users").document(uid).collection("settings").document("preferences")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserPreferences::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: UserPreferences(userId = uid)
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun saveUserPreferences(
        defaultGasTargets: List<String>,
        defaultGroceryTargets: List<String>,
        defaultTransitTargets: List<String> = emptyList(),
        defaultPrescriptionTargets: List<String> = emptyList(),
        defaultMiscTargets: List<String> = emptyList(),
        defaultWarrantyTargets: List<String> = emptyList()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/preferences"
        return try {
            val uid = requireUserId()
            val cleanGas = defaultGasTargets.filter { it.isNotBlank() }.distinct().take(15)
            val cleanGrocery = defaultGroceryTargets.filter { it.isNotBlank() }.distinct().take(15)
            val cleanTransit = defaultTransitTargets.filter { it.isNotBlank() }.distinct().take(15)
            val cleanPrescription = defaultPrescriptionTargets.filter { it.isNotBlank() }.distinct().take(15)
            val cleanMisc = defaultMiscTargets.filter { it.isNotBlank() }.distinct().take(15)
            val cleanWarranty = defaultWarrantyTargets.filter { it.isNotBlank() }.distinct().take(15)
            val docRef = db.collection("users").document(uid).collection("settings").document("preferences")
            docPath = docRef.path
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "defaultGasTargets" to cleanGas,
                        "defaultGroceryTargets" to cleanGrocery,
                        "defaultTransitTargets" to cleanTransit,
                        "defaultPrescriptionTargets" to cleanPrescription,
                        "defaultMiscTargets" to cleanMisc,
                        "defaultWarrantyTargets" to cleanWarranty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "defaultGasTargets" to cleanGas,
                        "defaultGroceryTargets" to cleanGrocery,
                        "defaultTransitTargets" to cleanTransit,
                        "defaultPrescriptionTargets" to cleanPrescription,
                        "defaultMiscTargets" to cleanMisc,
                        "defaultWarrantyTargets" to cleanWarranty,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Receipts ----------------

    fun observeReceipts(uid: String, householdId: String? = null): Flow<List<Receipt>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "${scopePath(uid, householdId)}/receipts"
        emitAll(
            scopeDoc(uid, householdId).collection("receipts")
                .orderBy("purchaseDate", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Receipt::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Receipt> { it.purchaseDate }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun addReceipt(
        receipt: Receipt,
        imageBytes: ByteArray? = null,
        householdId: String? = null
    ): Result<String> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/receipts"
        return try {
            val uid = requireUserId()
            require(receipt.merchantName.isNotBlank()) { "Store or station name is required." }
            require(receipt.total in 0.0..100000.0) { "Total must be between $0 and $100,000." }
            val rootDoc = scopeDoc(uid, householdId)
            val docRef = rootDoc.collection("receipts").document()
            docPath = docRef.path
            val encodedImage = encodeValidatedJpeg(imageBytes)
            val finalCount = if (encodedImage != null) 1 else 0
            val finalReceipt = receipt.copy(hasImage = finalCount > 0, imageCount = finalCount)
            if (encodedImage != null && imageBytes != null) {
                val imgRef = rootDoc.collection("receiptImages").document(docRef.id)
                val batch = db.batch()
                batch.set(docRef, finalReceipt.toCreateMap(uid))
                batch.set(
                    imgRef,
                    mapOf(
                        "userId" to uid,
                        "mimeType" to "image/jpeg",
                        "imageBase64" to encodedImage,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
                imageCache.put(cacheKey(uid, householdId, docRef.id), imageBytes)
            } else {
                docRef.set(finalReceipt.toCreateMap(uid)).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun resolveTargetReceiptDoc(
        rootDoc: DocumentReference,
        receipt: Receipt
    ): DocumentSnapshot? {
        if (receipt.id.isNotBlank()) {
            val direct = rootDoc.collection("receipts").document(receipt.id).get().await()
            if (direct.exists()) return direct
        }
        val cleanMerchant = receipt.merchantName.trim()
        if (cleanMerchant.isBlank()) return null
        val cleanDate = sanitizeIsoDate(receipt.purchaseDate)
        val candidates = rootDoc.collection("receipts")
            .whereEqualTo("purchaseDate", cleanDate)
            .get()
            .await()
            .documents
            .filter { snap ->
                val m = snap.getString("merchantName")?.trim().orEmpty()
                val t = snap.getDouble("total") ?: 0.0
                m.equals(cleanMerchant, ignoreCase = true) && abs(t - receipt.total) < 0.01
            }
        return if (candidates.size == 1) candidates.first() else null
    }

    suspend fun findVaultsContainingReceipt(
        receipt: Receipt,
        allHouseholdIds: List<String>
    ): Result<Set<String?>> {
        if (receipt.id.isBlank()) return Result.success(emptySet())
        return try {
            val uid = requireUserId()
            val scopes: List<String?> = listOf<String?>(null) + allHouseholdIds.distinct()
            val found = coroutineScope {
                scopes.map { hhId ->
                    async {
                        val exists = try {
                            resolveTargetReceiptDoc(scopeDoc(uid, hhId), receipt) != null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        if (exists) hhId to true else hhId to false
                    }
                }.awaitAll()
            }.filter { it.second }.map { it.first }.toSet()
            Result.success(found)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addReceiptToDestinations(
        receipt: Receipt,
        imageBytesList: List<ByteArray>,
        destination: SaveDestination,
        sourceVehicleScopeHouseholdId: String? = null
    ): Result<String> {
        var docPath = "receipts"
        return try {
            val uid = requireUserId()
            require(receipt.merchantName.isNotBlank()) { "Store or station name is required." }
            require(receipt.total in 0.0..100000.0) { "Total must be between $0 and $100,000." }

            val targetHouseholds = destination.householdIds.filter { it.isNotBlank() }.distinct()
            val canPersonal = destination.saveToPersonal || targetHouseholds.isEmpty()
            val validPhotos = imageBytesList.take(MAX_RECEIPT_PHOTOS).mapNotNull { bytes ->
                encodeValidatedJpeg(bytes)?.let { b64 -> bytes to b64 }
            }
            // Generate a single shared document ID so all selected vaults stay linked and deduplicated
            val docId = db.collection("users").document(uid).collection("receipts").document().id
            val batch = db.batch()
            val copiedVehicleTargets = mutableSetOf<String?>()

            suspend fun queueWrite(targetHhId: String?, groupIds: List<String>) {
                val rootDoc = scopeDoc(uid, targetHhId)
                val docRef = rootDoc.collection("receipts").document(docId)
                docPath = docRef.path
                val finalReceipt = receipt.copy(
                    hasImage = validPhotos.isNotEmpty(),
                    imageCount = validPhotos.size,
                    groupIds = if (targetHhId == null) groupIds.distinct().take(20) else emptyList()
                )
                batch.set(docRef, finalReceipt.toCreateMap(uid))
                validPhotos.forEachIndexed { idx, (_, encoded) ->
                    val slotDocId = receiptImageDocId(docId, idx)
                    batch.set(
                        rootDoc.collection("receiptImages").document(slotDocId),
                        mapOf(
                            "userId" to uid,
                            "mimeType" to "image/jpeg",
                            "imageBase64" to encoded,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                // Keep linked vehicle present in target scope when cross-saving a gas receipt
                if (receipt.parsedType == ReceiptType.GAS && receipt.vehicleId.isNotBlank() && copiedVehicleTargets.add(targetHhId)) {
                    val targetVehRef = rootDoc.collection("vehicles").document(receipt.vehicleId)
                    if (!targetVehRef.get().await().exists()) {
                        val srcVehSnap = scopeDoc(uid, sourceVehicleScopeHouseholdId)
                            .collection("vehicles").document(receipt.vehicleId).get().await()
                        val srcVeh = srcVehSnap.toObject(Vehicle::class.java)
                        if (srcVeh != null) {
                            batch.set(targetVehRef, srcVeh.toCreateMap(uid))
                        }
                    }
                }
            }

            for (hhId in targetHouseholds) {
                queueWrite(hhId, emptyList())
            }
            if (canPersonal) {
                queueWrite(null, destination.personalGroupIds)
            }
            batch.commit().await()

            validPhotos.forEachIndexed { idx, (rawBytes, _) ->
                val slotDocId = receiptImageDocId(docId, idx)
                for (hhId in targetHouseholds) {
                    imageCache.put(cacheKey(uid, hhId, slotDocId), rawBytes)
                }
                if (canPersonal) {
                    imageCache.put(cacheKey(uid, null, slotDocId), rawBytes)
                }
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun copyExistingReceiptToScope(
        receipt: Receipt,
        imageBytes: ByteArray?,
        targetHouseholdId: String?,
        sourceHouseholdId: String?,
        personalGroupIds: List<String>? = null
    ): Result<Unit> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", targetHouseholdId)}/receipts/${receipt.id}"
        return try {
            val uid = requireUserId()
            require(receipt.id.isNotBlank()) { "Receipt ID is missing." }
            val targetRoot = scopeDoc(uid, targetHouseholdId)
            val sourceRoot = scopeDoc(uid, sourceHouseholdId)

            val existingSnap = resolveTargetReceiptDoc(targetRoot, receipt)
            val targetDocId = existingSnap?.id ?: receipt.id
            val docRef = targetRoot.collection("receipts").document(targetDocId)
            docPath = docRef.path

            val sourceImages: List<ByteArray> = if (imageBytes != null) {
                listOf(imageBytes)
            } else if (receipt.effectiveImageCount > 0) {
                getReceiptImages(receipt.id, receipt.effectiveImageCount, householdId = sourceHouseholdId)
                    .getOrDefault(emptyList())
            } else emptyList()
            val validPhotos = sourceImages.take(MAX_RECEIPT_PHOTOS).mapNotNull { bytes ->
                encodeValidatedJpeg(bytes)?.let { b64 -> bytes to b64 }
            }

            val preservedPersonalGroups = if (targetHouseholdId == null) {
                personalGroupIds ?: (existingSnap?.get("groupIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            } else {
                emptyList()
            }
            val existingImgCount = existingSnap?.getLong("imageCount")?.toInt()
                ?: if (existingSnap?.getBoolean("hasImage") == true) 1 else 0
            val finalImgCount = maxOf(validPhotos.size, existingImgCount).coerceIn(0, MAX_RECEIPT_PHOTOS)
            val finalReceipt = receipt.copy(
                hasImage = finalImgCount > 0,
                imageCount = finalImgCount,
                groupIds = preservedPersonalGroups.distinct().take(20)
            )
            val batch = db.batch()
            if (existingSnap != null) {
                batch.update(docRef, finalReceipt.toUpdateMap())
            } else {
                batch.set(docRef, finalReceipt.toCreateMap(uid))
            }
            validPhotos.forEachIndexed { idx, (_, encoded) ->
                val imgRef = targetRoot.collection("receiptImages").document(receiptImageDocId(targetDocId, idx))
                val imgExists = imgRef.get().await().exists()
                if (imgExists) {
                    batch.update(
                        imgRef,
                        mapOf(
                            "mimeType" to "image/jpeg",
                            "imageBase64" to encoded,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        imgRef,
                        mapOf(
                            "userId" to uid,
                            "mimeType" to "image/jpeg",
                            "imageBase64" to encoded,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            if (receipt.parsedType == ReceiptType.GAS && receipt.vehicleId.isNotBlank()) {
                val targetVehRef = targetRoot.collection("vehicles").document(receipt.vehicleId)
                if (!targetVehRef.get().await().exists()) {
                    val srcVeh = sourceRoot.collection("vehicles").document(receipt.vehicleId).get().await()
                        .toObject(Vehicle::class.java)
                    if (srcVeh != null) batch.set(targetVehRef, srcVeh.toCreateMap(uid))
                }
            }
            batch.commit().await()
            validPhotos.forEachIndexed { idx, (rawBytes, _) ->
                imageCache.put(cacheKey(uid, targetHouseholdId, receiptImageDocId(targetDocId, idx)), rawBytes)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReceipt(
        receipt: Receipt,
        updatedPhotos: List<ByteArray>? = null,
        photosChanged: Boolean = false,
        householdId: String? = null,
        allHouseholdIds: List<String> = emptyList()
    ): Result<Int> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/receipts/${receipt.id}"
        return try {
            val uid = requireUserId()
            require(receipt.id.isNotBlank()) { "Receipt ID is missing." }
            require(receipt.merchantName.isNotBlank()) { "Store or station name is required." }
            require(receipt.total in 0.0..100000.0) { "Total must be between $0 and $100,000." }
            val rootDoc = scopeDoc(uid, householdId)
            val docRef = rootDoc.collection("receipts").document(receipt.id)
            docPath = docRef.path

            val validUpdatedPhotos = if (photosChanged) {
                updatedPhotos.orEmpty().take(MAX_RECEIPT_PHOTOS).mapNotNull { bytes ->
                    encodeValidatedJpeg(bytes)?.let { b64 -> bytes to b64 }
                }
            } else null

            if (validUpdatedPhotos != null) {
                val finalCount = validUpdatedPhotos.size
                val finalReceipt = receipt.copy(hasImage = finalCount > 0, imageCount = finalCount)
                val batch = db.batch()
                batch.update(docRef, finalReceipt.toUpdateMap())
                // Write contiguous slots 0..n-1 and delete any leftover tail slots up to MAX_RECEIPT_PHOTOS - 1
                for (slot in 0 until MAX_RECEIPT_PHOTOS) {
                    val slotDocId = receiptImageDocId(receipt.id, slot)
                    val imgRef = rootDoc.collection("receiptImages").document(slotDocId)
                    if (slot < validUpdatedPhotos.size) {
                        val (_, encoded) = validUpdatedPhotos[slot]
                        val exists = imgRef.get().await().exists()
                        if (exists) {
                            batch.update(
                                imgRef,
                                mapOf(
                                    "mimeType" to "image/jpeg",
                                    "imageBase64" to encoded,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        } else {
                            batch.set(
                                imgRef,
                                mapOf(
                                    "userId" to uid,
                                    "mimeType" to "image/jpeg",
                                    "imageBase64" to encoded,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    } else {
                        batch.delete(imgRef)
                    }
                }
                batch.commit().await()
                for (slot in 0 until MAX_RECEIPT_PHOTOS) {
                    val slotDocId = receiptImageDocId(receipt.id, slot)
                    if (slot < validUpdatedPhotos.size) {
                        imageCache.put(cacheKey(uid, householdId, slotDocId), validUpdatedPhotos[slot].first)
                    } else {
                        imageCache.remove(cacheKey(uid, householdId, slotDocId))
                    }
                }
            } else {
                docRef.update(receipt.toUpdateMap()).await()
            }

            // Auto-sync edits & multi-photo changes to all other vaults that contain this receipt
            var syncedSiblingCount = 0
            val siblingScopes: List<String?> = (listOf<String?>(null) + allHouseholdIds.distinct())
                .filter { it != householdId }
            var lazySourcePhotos: List<ByteArray>? = null
            var lazySourceFetched = false

            for (siblingHhId in siblingScopes) {
                try {
                    val siblingRoot = scopeDoc(uid, siblingHhId)
                    val targetSnap = resolveTargetReceiptDoc(siblingRoot, receipt) ?: continue
                    val targetDocId = targetSnap.id
                    val targetDocRef = siblingRoot.collection("receipts").document(targetDocId)

                    val preservedGroups = if (siblingHhId == null) {
                        (targetSnap.get("groupIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
                    } else {
                        emptyList()
                    }

                    val batch = db.batch()
                    var finalImageCount = when {
                        validUpdatedPhotos != null -> validUpdatedPhotos.size
                        else -> maxOf(
                            receipt.effectiveImageCount,
                            targetSnap.getLong("imageCount")?.toInt()
                                ?: if (targetSnap.getBoolean("hasImage") == true) 1 else 0
                        ).coerceIn(0, MAX_RECEIPT_PHOTOS)
                    }

                    if (validUpdatedPhotos != null) {
                        for (slot in 0 until MAX_RECEIPT_PHOTOS) {
                            val slotDocId = receiptImageDocId(targetDocId, slot)
                            val targetImgRef = siblingRoot.collection("receiptImages").document(slotDocId)
                            if (slot < validUpdatedPhotos.size) {
                                val (rawBytes, encoded) = validUpdatedPhotos[slot]
                                val exists = targetImgRef.get().await().exists()
                                if (exists) {
                                    batch.update(
                                        targetImgRef,
                                        mapOf(
                                            "mimeType" to "image/jpeg",
                                            "imageBase64" to encoded,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                } else {
                                    batch.set(
                                        targetImgRef,
                                        mapOf(
                                            "userId" to uid,
                                            "mimeType" to "image/jpeg",
                                            "imageBase64" to encoded,
                                            "createdAt" to FieldValue.serverTimestamp(),
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                }
                                imageCache.put(cacheKey(uid, siblingHhId, slotDocId), rawBytes)
                            } else {
                                batch.delete(targetImgRef)
                                imageCache.remove(cacheKey(uid, siblingHhId, slotDocId))
                            }
                        }
                    } else if (receipt.effectiveImageCount > 0) {
                        val siblingCount = targetSnap.getLong("imageCount")?.toInt()
                            ?: if (targetSnap.getBoolean("hasImage") == true) 1 else 0
                        if (siblingCount < receipt.effectiveImageCount) {
                            // Heal missing photo slots in sibling vault automatically
                            if (!lazySourceFetched) {
                                lazySourcePhotos = getReceiptImages(
                                    receipt.id,
                                    receipt.effectiveImageCount,
                                    householdId = householdId
                                ).getOrDefault(emptyList())
                                lazySourceFetched = true
                            }
                            val healList = lazySourcePhotos.orEmpty()
                            healList.forEachIndexed { slot, rawBytes ->
                                val slotDocId = receiptImageDocId(targetDocId, slot)
                                val targetImgRef = siblingRoot.collection("receiptImages").document(slotDocId)
                                if (!targetImgRef.get().await().exists()) {
                                    val encoded = encodeValidatedJpeg(rawBytes)
                                    if (encoded != null) {
                                        batch.set(
                                            targetImgRef,
                                            mapOf(
                                                "userId" to uid,
                                                "mimeType" to "image/jpeg",
                                                "imageBase64" to encoded,
                                                "createdAt" to FieldValue.serverTimestamp(),
                                                "updatedAt" to FieldValue.serverTimestamp()
                                            )
                                        )
                                        imageCache.put(cacheKey(uid, siblingHhId, slotDocId), rawBytes)
                                    }
                                }
                            }
                            if (healList.isNotEmpty()) {
                                finalImageCount = healList.size.coerceIn(0, MAX_RECEIPT_PHOTOS)
                            }
                        }
                    }

                    val syncedReceipt = receipt.copy(
                        hasImage = finalImageCount > 0,
                        imageCount = finalImageCount,
                        groupIds = preservedGroups.distinct().take(20)
                    )
                    batch.update(targetDocRef, syncedReceipt.toUpdateMap())

                    if (receipt.parsedType == ReceiptType.GAS && receipt.vehicleId.isNotBlank()) {
                        val targetVehRef = siblingRoot.collection("vehicles").document(receipt.vehicleId)
                        if (!targetVehRef.get().await().exists()) {
                            val srcVeh = rootDoc.collection("vehicles").document(receipt.vehicleId).get().await()
                                .toObject(Vehicle::class.java)
                            if (srcVeh != null) batch.set(targetVehRef, srcVeh.toCreateMap(uid))
                        }
                    }

                    batch.commit().await()
                    syncedSiblingCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Best-effort per sibling so transient/stale household doesn't fail primary save
                }
            }

            Result.success(syncedSiblingCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun getReceiptImage(receiptId: String, householdId: String? = null): Result<ByteArray?> =
        getReceiptImageByDocId(receiptId, householdId)

    private suspend fun getReceiptImageByDocId(docId: String, householdId: String? = null): Result<ByteArray?> {
        if (docId.isBlank()) return Result.success(null)
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val key = cacheKey(uidPreview, householdId, docId)
        imageCache.get(key)?.let { return Result.success(it) }
        var docPath = "${scopePath(uidPreview, householdId)}/receiptImages/$docId"
        return try {
            val uid = requireUserId()
            val imgRef = scopeDoc(uid, householdId).collection("receiptImages").document(docId)
            docPath = imgRef.path
            val snap = imgRef.get().await()
            val b64 = snap.getString("imageBase64")
            if (b64.isNullOrBlank()) {
                Result.success(null)
            } else {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                imageCache.put(cacheKey(uid, householdId, docId), bytes)
                Result.success(bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun getReceiptImages(
        receiptId: String,
        imageCount: Int,
        householdId: String? = null
    ): Result<List<ByteArray>> {
        if (receiptId.isBlank()) return Result.success(emptyList())
        val slots = imageCount.coerceIn(0, MAX_RECEIPT_PHOTOS)
        if (slots == 0) return Result.success(emptyList())
        return try {
            val photos = coroutineScope {
                (0 until slots).map { slot ->
                    async {
                        val docId = receiptImageDocId(receiptId, slot)
                        getReceiptImageByDocId(docId, householdId).getOrNull()
                    }
                }.awaitAll()
            }.filterNotNull()
            Result.success(photos)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun copyReceiptImagesBetweenScopes(
        uid: String,
        sourceRoot: DocumentReference,
        sourceReceiptId: String,
        targetRoot: DocumentReference,
        targetReceiptId: String,
        count: Int
    ): Int {
        var copied = 0
        for (slot in 0 until count.coerceIn(0, MAX_RECEIPT_PHOTOS)) {
            val srcId = receiptImageDocId(sourceReceiptId, slot)
            val dstId = receiptImageDocId(targetReceiptId, slot)
            val dstRef = targetRoot.collection("receiptImages").document(dstId)
            if (dstRef.get().await().exists()) {
                copied++
                continue
            }
            val srcSnap = sourceRoot.collection("receiptImages").document(srcId).get().await()
            val b64 = srcSnap.getString("imageBase64")
            if (!b64.isNullOrBlank() && b64.length <= 650_000) {
                dstRef.set(
                    mapOf(
                        "userId" to uid,
                        "mimeType" to "image/jpeg",
                        "imageBase64" to b64,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                copied++
            }
        }
        return copied
    }

    suspend fun deleteReceipt(receiptId: String, householdId: String? = null): Result<Unit> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/receipts/$receiptId"
        return try {
            val uid = requireUserId()
            require(receiptId.isNotBlank()) { "Receipt ID is missing." }
            val rootDoc = scopeDoc(uid, householdId)
            val docRef = rootDoc.collection("receipts").document(receiptId)
            docPath = docRef.path
            val batch = db.batch()
            batch.delete(docRef)
            for (slot in 0 until MAX_RECEIPT_PHOTOS) {
                batch.delete(rootDoc.collection("receiptImages").document(receiptImageDocId(receiptId, slot)))
            }
            batch.commit().await()
            for (slot in 0 until MAX_RECEIPT_PHOTOS) {
                imageCache.remove(cacheKey(uid, householdId, receiptImageDocId(receiptId, slot)))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun encodeValidatedJpeg(bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        require(encoded.length <= 650_000) { "Receipt photo is too large to save. Please try another image." }
        return encoded
    }

    // ---------------- Vehicles (Garage) ----------------

    fun observeVehicles(uid: String, householdId: String? = null): Flow<List<Vehicle>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "${scopePath(uid, householdId)}/vehicles"
        emitAll(
            scopeDoc(uid, householdId).collection("vehicles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Vehicle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun saveVehicle(vehicle: Vehicle, householdId: String? = null): Result<String> {
        val isNew = vehicle.id.isBlank()
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/vehicles/${vehicle.id}"
        return try {
            val uid = requireUserId()
            require(vehicle.name.isNotBlank()) { "Vehicle name is required." }
            val col = scopeDoc(uid, householdId).collection("vehicles")
            val docRef = if (isNew) col.document() else col.document(vehicle.id)
            docPath = docRef.path
            if (isNew) {
                docRef.set(vehicle.toCreateMap(uid)).await()
            } else {
                docRef.update(vehicle.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicleId: String, householdId: String? = null): Result<Unit> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            require(vehicleId.isNotBlank()) { "Vehicle ID is missing." }
            val docRef = scopeDoc(uid, householdId).collection("vehicles").document(vehicleId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---------------- Card Profiles (People & Initials) ----------------

    fun observeCardProfiles(uid: String, householdId: String? = null): Flow<List<CardProfile>> = flow {
        require(uid.isNotBlank()) { "Authenticated user ID required." }
        val path = "${scopePath(uid, householdId)}/cardProfiles"
        emitAll(
            scopeDoc(uid, householdId).collection("cardProfiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CardProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.personInitials.ifBlank { it.cardLast4 } }
                }
                .catch { error ->
                    handleFlowError(error, uid, path)
                    throw error
                }
        )
    }

    suspend fun saveCardProfile(card: CardProfile, householdId: String? = null): Result<String> {
        val isNew = card.id.isBlank()
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/cardProfiles/${card.id}"
        return try {
            val uid = requireUserId()
            val cleanLast4 = sanitizeCardLast4(card.cardLast4)
            require(cleanLast4.length == 4) { "Enter exactly 4 card digits." }
            require(card.personInitials.isNotBlank()) { "Person initials are required." }
            require(card.personName.isNotBlank()) { "Person name is required." }
            val col = scopeDoc(uid, householdId).collection("cardProfiles")
            val docRef = if (isNew) col.document() else col.document(card.id)
            docPath = docRef.path
            val normalized = card.copy(cardLast4 = cleanLast4)
            if (isNew) {
                docRef.set(normalized.toCreateMap(uid)).await()
            } else {
                docRef.update(normalized.toUpdateMap()).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCardProfile(cardId: String, householdId: String? = null): Result<Unit> {
        var docPath = "${scopePath(auth.currentUser?.uid ?: "unauthenticated", householdId)}/cardProfiles/$cardId"
        return try {
            val uid = requireUserId()
            require(cardId.isNotBlank()) { "Card ID is missing." }
            val docRef = scopeDoc(uid, householdId).collection("cardProfiles").document(cardId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowError(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }
}
