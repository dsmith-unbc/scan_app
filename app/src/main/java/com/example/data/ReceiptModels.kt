package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

const val LITERS_PER_US_GALLON = 3.785411784
const val KM_PER_MILE = 1.609344
const val MAX_RECEIPT_PHOTOS = 5
const val WARRANTY_EXPIRING_SOON_DAYS = 60L

fun receiptImageDocId(receiptId: String, slotIndex: Int): String =
    if (slotIndex <= 0) receiptId else "${receiptId}__${slotIndex}"

enum class ReceiptType(val wireValue: String, val displayLabel: String) {
    GAS("GAS", "Gas"),
    GROCERY("GROCERY", "Grocery"),
    TRANSIT("TRANSIT", "Transit"),
    PRESCRIPTION("PRESCRIPTION", "Prescriptions"),
    WARRANTY("WARRANTY", "Warranties"),
    MISC("MISC", "Misc");

    companion object {
        fun fromWire(raw: String?): ReceiptType =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: GROCERY
    }
}

enum class PrescriptionCategory(val wireValue: String, val displayLabel: String) {
    PHARMACY("PHARMACY", "Pharmacy"),
    EYE_CARE("EYE_CARE", "Eye Care");

    companion object {
        /** Legacy blank prescriptionCategory values default to PHARMACY for filtering/display. */
        fun fromWire(raw: String?): PrescriptionCategory =
            if (raw.equals(EYE_CARE.wireValue, ignoreCase = true)) EYE_CARE else PHARMACY
    }
}

enum class WarrantyStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRING_SOON("Expiring Soon"),
    EXPIRED("Expired"),
    LIFETIME("Lifetime")
}

val WARRANTY_DURATION_PRESETS: List<Pair<String, Int>> = listOf(
    "1 yr" to 12,
    "2 yr" to 24,
    "3 yr" to 36,
    "5 yr" to 60,
    "10 yr" to 120
)

enum class ReceiptSource(val wireValue: String) {
    AI_SCAN("AI_SCAN"),
    MANUAL("MANUAL");

    companion object {
        fun fromWire(raw: String?): ReceiptSource =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: MANUAL
    }
}

enum class FuelUnit(val wireValue: String, val shortLabel: String, val priceLabel: String) {
    GAL("GAL", "gal", "$/gal"),
    L("L", "L", "$/L");

    companion object {
        fun fromWire(raw: String?): FuelUnit =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: GAL
    }
}

enum class DistanceUnit(val wireValue: String, val shortLabel: String, val efficiencyLabel: String) {
    MI("MI", "mi", "MPG"),
    KM("KM", "km", "L/100km");

    companion object {
        fun fromWire(raw: String?): DistanceUnit =
            entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: MI
    }
}

enum class Season(val label: String) {
    WINTER("Winter"),
    SPRING("Spring"),
    SUMMER("Summer"),
    FALL("Fall");

    companion object {
        fun fromIsoDate(isoDate: String): Season {
            val month = isoDate.getOrNull(5)?.let {
                isoDate.substring(5, minOf(7, isoDate.length)).toIntOrNull()
            } ?: 1
            return when (month) {
                12, 1, 2 -> WINTER
                3, 4, 5 -> SPRING
                6, 7, 8 -> SUMMER
                else -> FALL
            }
        }
    }
}

val GROCERY_CATEGORIES = listOf(
    "Produce",
    "Dairy",
    "Meat & Deli",
    "Bakery",
    "Pantry",
    "Beverages",
    "Frozen",
    "Snacks",
    "Household",
    "Other"
)

val FUEL_GRADES = listOf(
    "Regular 87",
    "Midgrade 89",
    "Premium 91",
    "Premium 93",
    "Diesel",
    "E85"
)

@Keep
@IgnoreExtraProperties
data class ReceiptLineItem(
    val name: String = "",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
    val itemCategory: String = "Other"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(120),
        "quantity" to quantity.coerceIn(0.0, 10000.0).roundCurrency(3),
        "unitPrice" to unitPrice.coerceIn(0.0, 100000.0).roundCurrency(3),
        "lineTotal" to lineTotal.coerceIn(0.0, 100000.0).roundCurrency(2),
        "itemCategory" to itemCategory.trim().ifBlank { "Other" }.take(40)
    )
}

@Keep
@IgnoreExtraProperties
data class Vehicle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val make: String = "",
    val model: String = "",
    val year: Long = 0L,
    val licensePlate: String = "",
    val preferredDistanceUnit: String = DistanceUnit.KM.wireValue,
    val preferredFuelUnit: String = FuelUnit.L.wireValue,
    val defaultFuelGrade: String = "Regular 87",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val distanceUnit: DistanceUnit get() = DistanceUnit.fromWire(preferredDistanceUnit)
    val fuelUnit: FuelUnit get() = FuelUnit.fromWire(preferredFuelUnit)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().take(80),
        "make" to make.trim().take(50),
        "model" to model.trim().take(50),
        "year" to sanitizeVehicleYear(year),
        "licensePlate" to licensePlate.trim().uppercase(Locale.US).take(20),
        "preferredDistanceUnit" to distanceUnit.wireValue,
        "preferredFuelUnit" to fuelUnit.wireValue,
        "defaultFuelGrade" to defaultFuelGrade.trim().take(40),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "make" to make.trim().take(50),
        "model" to model.trim().take(50),
        "year" to sanitizeVehicleYear(year),
        "licensePlate" to licensePlate.trim().uppercase(Locale.US).take(20),
        "preferredDistanceUnit" to distanceUnit.wireValue,
        "preferredFuelUnit" to fuelUnit.wireValue,
        "defaultFuelGrade" to defaultFuelGrade.trim().take(40),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CardProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cardLast4: String = "",
    val cardLabel: String = "",
    val personInitials: String = "",
    val personName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "cardLast4" to cardLast4.filter(Char::isDigit).takeLast(4),
        "cardLabel" to cardLabel.trim().take(60),
        "personInitials" to personInitials.trim().uppercase(Locale.US).take(6),
        "personName" to personName.trim().take(60),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "cardLast4" to cardLast4.filter(Char::isDigit).takeLast(4),
        "cardLabel" to cardLabel.trim().take(60),
        "personInitials" to personInitials.trim().uppercase(Locale.US).take(6),
        "personName" to personName.trim().take(60),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val name: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val memberEmails: List<String> = emptyList(),
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

private const val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val INVITE_RANDOM = SecureRandom()

fun generateInviteCode(length: Int = 8): String =
    buildString(length) {
        repeat(length) {
            append(INVITE_ALPHABET[INVITE_RANDOM.nextInt(INVITE_ALPHABET.length)])
        }
    }

const val TARGET_SHARED = "SHARED"
const val TARGET_PERSONAL = "PERSONAL"
const val TARGET_GROUP_PREFIX = "GROUP:"
const val TARGET_HOUSEHOLD_PREFIX = "HOUSEHOLD:"

val VAULT_GROUP_COLORS = listOf("EMERALD", "AMBER", "BLUE", "ROSE", "VIOLET", "SLATE")

fun groupTargetToken(groupId: String): String = "$TARGET_GROUP_PREFIX$groupId"

fun parseGroupIdFromToken(token: String): String? =
    if (token.startsWith(TARGET_GROUP_PREFIX)) token.removePrefix(TARGET_GROUP_PREFIX).takeIf { it.isNotBlank() } else null

fun householdTargetToken(householdId: String): String = "$TARGET_HOUSEHOLD_PREFIX$householdId"

fun parseHouseholdIdFromToken(token: String): String? =
    if (token.startsWith(TARGET_HOUSEHOLD_PREFIX)) token.removePrefix(TARGET_HOUSEHOLD_PREFIX).takeIf { it.isNotBlank() } else null

@Keep
@IgnoreExtraProperties
data class VaultGroup(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorKey: String = "EMERALD",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "name" to name.trim().take(60),
        "colorKey" to if (colorKey in VAULT_GROUP_COLORS) colorKey else "EMERALD",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(60),
        "colorKey" to if (colorKey in VAULT_GROUP_COLORS) colorKey else "EMERALD",
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    val userId: String = "",
    val defaultGasTargets: List<String> = emptyList(),
    val defaultGroceryTargets: List<String> = emptyList(),
    val defaultTransitTargets: List<String> = emptyList(),
    val defaultPrescriptionTargets: List<String> = emptyList(),
    val defaultMiscTargets: List<String> = emptyList(),
    val defaultWarrantyTargets: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun targetsForType(
        type: ReceiptType,
        validHouseholdIds: Set<String>,
        fallbackHouseholdId: String?,
        validGroupIds: Set<String>
    ): Set<String> {
        val raw = when (type) {
            ReceiptType.GAS -> defaultGasTargets
            ReceiptType.GROCERY -> defaultGroceryTargets
            ReceiptType.TRANSIT -> defaultTransitTargets
            ReceiptType.PRESCRIPTION -> defaultPrescriptionTargets
            ReceiptType.WARRANTY -> defaultWarrantyTargets
            ReceiptType.MISC -> defaultMiscTargets
        }
        val cleaned = raw.mapNotNull { token ->
            when {
                token == TARGET_SHARED -> fallbackHouseholdId
                    ?.takeIf { it in validHouseholdIds }
                    ?.let { householdTargetToken(it) }
                    ?: validHouseholdIds.firstOrNull()?.let { householdTargetToken(it) }
                token.startsWith(TARGET_HOUSEHOLD_PREFIX) -> {
                    val hhId = parseHouseholdIdFromToken(token)
                    if (hhId != null && hhId in validHouseholdIds) token else null
                }
                token == TARGET_PERSONAL -> TARGET_PERSONAL
                token.startsWith(TARGET_GROUP_PREFIX) -> {
                    if (parseGroupIdFromToken(token) in validGroupIds) token else null
                }
                else -> null
            }
        }.toMutableSet()
        // Selecting any personal sub-group automatically includes Personal Vault
        if (cleaned.any { it.startsWith(TARGET_GROUP_PREFIX) }) {
            cleaned.add(TARGET_PERSONAL)
        }
        return cleaned
    }
}

/** Resolves selected destination tokens into concrete multi-household & personal save flags. */
data class SaveDestination(
    val householdIds: List<String>,
    val saveToPersonal: Boolean,
    val personalGroupIds: List<String>
)

fun resolveSaveDestination(
    tokens: Set<String>,
    validHouseholdIds: Set<String>,
    activeHouseholdId: String?
): SaveDestination {
    val groupIds = tokens.mapNotNull { parseGroupIdFromToken(it) }.distinct().take(20)
    val hhIds = buildList {
        tokens.forEach { token ->
            val parsed = parseHouseholdIdFromToken(token)
            if (parsed != null && parsed in validHouseholdIds) {
                add(parsed)
            } else if (token == TARGET_SHARED) {
                val fallback = activeHouseholdId?.takeIf { it in validHouseholdIds }
                    ?: validHouseholdIds.firstOrNull()
                if (fallback != null) add(fallback)
            }
        }
    }.distinct()
    val toPersonal = (TARGET_PERSONAL in tokens) || groupIds.isNotEmpty()
    return if (hhIds.isEmpty() && !toPersonal) {
        val fallbackHh = activeHouseholdId?.takeIf { it in validHouseholdIds }
        if (fallbackHh != null) SaveDestination(listOf(fallbackHh), false, emptyList())
        else SaveDestination(emptyList(), true, emptyList())
    } else {
        SaveDestination(hhIds, toPersonal, if (toPersonal) groupIds else emptyList())
    }
}

@Keep
@IgnoreExtraProperties
data class Receipt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val merchantName: String = "",
    val receiptType: String = ReceiptType.GROCERY.wireValue,
    val purchaseDate: String = todayIsoDate(),
    val subtotal: Double = 0.0,
    val tax: Double = 0.0,
    val total: Double = 0.0,
    val paymentMethod: String = "",
    val merchantAddress: String = "",
    val notes: String = "",
    val gallons: Double = 0.0,
    val pricePerGallon: Double = 0.0,
    val fuelGrade: String = "",
    val odometer: Double = 0.0,
    val lineItems: List<ReceiptLineItem> = emptyList(),
    val source: String = ReceiptSource.MANUAL.wireValue,
    // Extended Garage, Unit, Location & Card/Buyer fields (backward compatible defaults)
    val fuelUnit: String = FuelUnit.GAL.wireValue,
    val distanceUnit: String = DistanceUnit.MI.wireValue,
    val fuelVolume: Double = 0.0,
    val pricePerUnit: Double = 0.0,
    val vehicleId: String = "",
    val vehicleName: String = "",
    val cardLast4: String = "",
    val buyerInitials: String = "",
    val buyerName: String = "",
    val region: String = "",
    val provinceState: String = "",
    val country: String = "",
    val distanceTraveled: Double = 0.0,
    val hasImage: Boolean = false,
    val imageCount: Int = 0,
    val groupIds: List<String> = emptyList(),
    val customCategory: String = "",
    val prescriptionCategory: String = "",
    val warrantyMonths: Int = 0,
    val warrantyLifetime: Boolean = false,
    val warrantyExpiryDate: String = "",
    val warrantyProduct: String = "",
    val warrantySerial: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: ReceiptType get() = ReceiptType.fromWire(receiptType)
    val parsedSource: ReceiptSource get() = ReceiptSource.fromWire(source)
    val parsedFuelUnit: FuelUnit get() = FuelUnit.fromWire(fuelUnit)
    val parsedDistanceUnit: DistanceUnit get() = DistanceUnit.fromWire(distanceUnit)
    val parsedPrescriptionCategory: PrescriptionCategory
        get() = PrescriptionCategory.fromWire(prescriptionCategory)
    val isEyeCare: Boolean
        get() = parsedType == ReceiptType.PRESCRIPTION && parsedPrescriptionCategory == PrescriptionCategory.EYE_CARE
    val effectiveImageCount: Int
        get() = when {
            imageCount > 0 -> imageCount.coerceIn(0, MAX_RECEIPT_PHOTOS)
            hasImage -> 1
            else -> 0
        }

    /** Effective volume in the receipt's native [parsedFuelUnit]. */
    val effectiveFuelVolume: Double
        get() = if (fuelVolume > 0.0) fuelVolume else gallons

    /** Effective unit price in the receipt's native [parsedFuelUnit]. */
    val effectivePricePerUnit: Double
        get() = if (pricePerUnit > 0.0) pricePerUnit else pricePerGallon

    /** Volume normalized to US gallons for cross-receipt comparisons. */
    val volumeInGallons: Double
        get() = when {
            gallons > 0.0 && parsedFuelUnit == FuelUnit.GAL -> gallons
            effectiveFuelVolume > 0.0 && parsedFuelUnit == FuelUnit.L -> effectiveFuelVolume / LITERS_PER_US_GALLON
            else -> gallons
        }

    /** Volume normalized to liters for metric calculations. */
    val volumeInLiters: Double
        get() = volumeInGallons * LITERS_PER_US_GALLON

    /** Price normalized to $/gallon. */
    val normalizedPricePerGallon: Double
        get() = when {
            pricePerGallon > 0.0 && parsedFuelUnit == FuelUnit.GAL -> pricePerGallon
            effectivePricePerUnit > 0.0 && parsedFuelUnit == FuelUnit.L -> effectivePricePerUnit * LITERS_PER_US_GALLON
            volumeInGallons > 0.0 && total > 0.0 -> total / volumeInGallons
            else -> 0.0
        }

    /** Price normalized to $/liter. */
    val normalizedPricePerLiter: Double
        get() = normalizedPricePerGallon / LITERS_PER_US_GALLON

    /** Odometer normalized to kilometers. */
    val odometerKm: Double
        get() = if (odometer <= 0.0) 0.0 else if (parsedDistanceUnit == DistanceUnit.KM) odometer else odometer * KM_PER_MILE

    /** Odometer normalized to miles. */
    val odometerMiles: Double
        get() = if (odometer <= 0.0) 0.0 else if (parsedDistanceUnit == DistanceUnit.MI) odometer else odometer / KM_PER_MILE

    /** Manual trip distance normalized to kilometers. */
    val distanceTraveledKm: Double
        get() = if (distanceTraveled <= 0.0) 0.0 else if (parsedDistanceUnit == DistanceUnit.KM) distanceTraveled else distanceTraveled * KM_PER_MILE

    /** Manual trip distance normalized to miles. */
    val distanceTraveledMiles: Double
        get() = if (distanceTraveled <= 0.0) 0.0 else if (parsedDistanceUnit == DistanceUnit.MI) distanceTraveled else distanceTraveled / KM_PER_MILE

    val season: Season get() = Season.fromIsoDate(purchaseDate)
    val yearString: String get() = if (purchaseDate.length >= 4) purchaseDate.substring(0, 4) else ""
    val yearMonthString: String get() = if (purchaseDate.length >= 7) purchaseDate.substring(0, 7) else ""

    val locationSummary: String
        get() = listOf(region, provinceState, country)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(", ")

    fun toCreateMap(ownerUid: String): Map<String, Any> {
        val cleanLast4 = sanitizeCardLast4(cardLast4)
        val normGal = if (parsedType == ReceiptType.GAS) {
            if (parsedFuelUnit == FuelUnit.L) (effectiveFuelVolume / LITERS_PER_US_GALLON) else effectiveFuelVolume
        } else 0.0
        val normPpg = if (parsedType == ReceiptType.GAS) {
            if (parsedFuelUnit == FuelUnit.L) (effectivePricePerUnit * LITERS_PER_US_GALLON) else effectivePricePerUnit
        } else 0.0
        return mapOf(
            "userId" to ownerUid,
            "merchantName" to merchantName.trim().take(120),
            "receiptType" to parsedType.wireValue,
            "purchaseDate" to sanitizeIsoDate(purchaseDate),
            "subtotal" to subtotal.coerceIn(0.0, 100000.0).roundCurrency(2),
            "tax" to tax.coerceIn(0.0, 100000.0).roundCurrency(2),
            "total" to total.coerceIn(0.0, 100000.0).roundCurrency(2),
            "paymentMethod" to paymentMethod.trim().take(60),
            "merchantAddress" to merchantAddress.trim().take(200),
            "notes" to notes.trim().take(500),
            "gallons" to normGal.coerceIn(0.0, 1000.0).roundCurrency(3),
            "pricePerGallon" to normPpg.coerceIn(0.0, 100.0).roundCurrency(3),
            "fuelGrade" to if (parsedType == ReceiptType.GAS) fuelGrade.trim().take(40) else "",
            "odometer" to if (parsedType == ReceiptType.GAS) odometer.coerceIn(0.0, 3_000_000.0).roundCurrency(1) else 0.0,
            "lineItems" to lineItems.take(100).map { it.toMap() },
            "source" to parsedSource.wireValue,
            "fuelUnit" to parsedFuelUnit.wireValue,
            "distanceUnit" to parsedDistanceUnit.wireValue,
            "fuelVolume" to if (parsedType == ReceiptType.GAS) effectiveFuelVolume.coerceIn(0.0, 2000.0).roundCurrency(3) else 0.0,
            "pricePerUnit" to if (parsedType == ReceiptType.GAS) effectivePricePerUnit.coerceIn(0.0, 100.0).roundCurrency(3) else 0.0,
            "vehicleId" to if (parsedType == ReceiptType.GAS) vehicleId.trim().take(128) else "",
            "vehicleName" to if (parsedType == ReceiptType.GAS) vehicleName.trim().take(100) else "",
            "cardLast4" to cleanLast4,
            "buyerInitials" to buyerInitials.trim().uppercase(Locale.US).take(8),
            "buyerName" to buyerName.trim().take(60),
            "region" to region.trim().take(80),
            "provinceState" to provinceState.trim().take(60),
            "country" to country.trim().take(60),
            "distanceTraveled" to if (parsedType == ReceiptType.GAS) distanceTraveled.coerceIn(0.0, 50000.0).roundCurrency(1) else 0.0,
            "hasImage" to (hasImage || imageCount > 0),
            "imageCount" to effectiveImageCount,
            "groupIds" to groupIds.filter { it.isNotBlank() }.distinct().take(20),
            "customCategory" to if (parsedType == ReceiptType.MISC) customCategory.trim().take(60) else "",
            "prescriptionCategory" to if (parsedType == ReceiptType.PRESCRIPTION) {
                parsedPrescriptionCategory.wireValue
            } else "",
            "warrantyMonths" to if (parsedType == ReceiptType.WARRANTY && !warrantyLifetime) {
                warrantyMonths.coerceIn(0, 1200)
            } else 0,
            "warrantyLifetime" to (parsedType == ReceiptType.WARRANTY && warrantyLifetime),
            "warrantyExpiryDate" to if (parsedType == ReceiptType.WARRANTY && !warrantyLifetime) {
                sanitizeOptionalIsoDate(warrantyExpiryDate)
            } else "",
            "warrantyProduct" to if (parsedType == ReceiptType.WARRANTY) warrantyProduct.trim().take(120) else "",
            "warrantySerial" to if (parsedType == ReceiptType.WARRANTY) warrantySerial.trim().take(80) else "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val cleanLast4 = sanitizeCardLast4(cardLast4)
        val normGal = if (parsedType == ReceiptType.GAS) {
            if (parsedFuelUnit == FuelUnit.L) (effectiveFuelVolume / LITERS_PER_US_GALLON) else effectiveFuelVolume
        } else 0.0
        val normPpg = if (parsedType == ReceiptType.GAS) {
            if (parsedFuelUnit == FuelUnit.L) (effectivePricePerUnit * LITERS_PER_US_GALLON) else effectivePricePerUnit
        } else 0.0
        return mapOf(
            "merchantName" to merchantName.trim().take(120),
            "receiptType" to parsedType.wireValue,
            "purchaseDate" to sanitizeIsoDate(purchaseDate),
            "subtotal" to subtotal.coerceIn(0.0, 100000.0).roundCurrency(2),
            "tax" to tax.coerceIn(0.0, 100000.0).roundCurrency(2),
            "total" to total.coerceIn(0.0, 100000.0).roundCurrency(2),
            "paymentMethod" to paymentMethod.trim().take(60),
            "merchantAddress" to merchantAddress.trim().take(200),
            "notes" to notes.trim().take(500),
            "gallons" to normGal.coerceIn(0.0, 1000.0).roundCurrency(3),
            "pricePerGallon" to normPpg.coerceIn(0.0, 100.0).roundCurrency(3),
            "fuelGrade" to if (parsedType == ReceiptType.GAS) fuelGrade.trim().take(40) else "",
            "odometer" to if (parsedType == ReceiptType.GAS) odometer.coerceIn(0.0, 3_000_000.0).roundCurrency(1) else 0.0,
            "lineItems" to lineItems.take(100).map { it.toMap() },
            "fuelUnit" to parsedFuelUnit.wireValue,
            "distanceUnit" to parsedDistanceUnit.wireValue,
            "fuelVolume" to if (parsedType == ReceiptType.GAS) effectiveFuelVolume.coerceIn(0.0, 2000.0).roundCurrency(3) else 0.0,
            "pricePerUnit" to if (parsedType == ReceiptType.GAS) effectivePricePerUnit.coerceIn(0.0, 100.0).roundCurrency(3) else 0.0,
            "vehicleId" to if (parsedType == ReceiptType.GAS) vehicleId.trim().take(128) else "",
            "vehicleName" to if (parsedType == ReceiptType.GAS) vehicleName.trim().take(100) else "",
            "cardLast4" to cleanLast4,
            "buyerInitials" to buyerInitials.trim().uppercase(Locale.US).take(8),
            "buyerName" to buyerName.trim().take(60),
            "region" to region.trim().take(80),
            "provinceState" to provinceState.trim().take(60),
            "country" to country.trim().take(60),
            "distanceTraveled" to if (parsedType == ReceiptType.GAS) distanceTraveled.coerceIn(0.0, 50000.0).roundCurrency(1) else 0.0,
            "hasImage" to (hasImage || imageCount > 0),
            "imageCount" to effectiveImageCount,
            "groupIds" to groupIds.filter { it.isNotBlank() }.distinct().take(20),
            "customCategory" to if (parsedType == ReceiptType.MISC) customCategory.trim().take(60) else "",
            "prescriptionCategory" to if (parsedType == ReceiptType.PRESCRIPTION) {
                parsedPrescriptionCategory.wireValue
            } else "",
            "warrantyMonths" to if (parsedType == ReceiptType.WARRANTY && !warrantyLifetime) {
                warrantyMonths.coerceIn(0, 1200)
            } else 0,
            "warrantyLifetime" to (parsedType == ReceiptType.WARRANTY && warrantyLifetime),
            "warrantyExpiryDate" to if (parsedType == ReceiptType.WARRANTY && !warrantyLifetime) {
                sanitizeOptionalIsoDate(warrantyExpiryDate)
            } else "",
            "warrantyProduct" to if (parsedType == ReceiptType.WARRANTY) warrantyProduct.trim().take(120) else "",
            "warrantySerial" to if (parsedType == ReceiptType.WARRANTY) warrantySerial.trim().take(80) else "",
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

data class VehicleFuelStats(
    val vehicle: Vehicle,
    val fillUpCount: Int,
    val totalGasCost: Double,
    val totalDistanceKm: Double,
    val totalDistanceMiles: Double,
    val totalLiters: Double,
    val totalGallons: Double,
    val avgPricePerLiter: Double,
    val avgPricePerGallon: Double,
    val litersPer100Km: Double,
    val mpg: Double,
    val receipts: List<Receipt>
)

fun findPreviousOdometerReceipt(
    allReceipts: List<Receipt>,
    vehicleId: String,
    currentReceiptId: String,
    currentDate: String,
    currentOdoKm: Double = 0.0
): Receipt? {
    if (vehicleId.isBlank()) return null
    return allReceipts
        .filter {
            it.parsedType == ReceiptType.GAS &&
                it.vehicleId == vehicleId &&
                it.odometer > 0.0 &&
                it.id != currentReceiptId &&
                (it.purchaseDate < currentDate ||
                    (it.purchaseDate == currentDate && (currentOdoKm <= 0.0 || it.odometerKm < currentOdoKm)))
        }
        .sortedWith(
            compareByDescending<Receipt> { it.purchaseDate }
                .thenByDescending { it.odometerKm }
        )
        .firstOrNull()
}

fun findNextOdometerReceipt(
    allReceipts: List<Receipt>,
    vehicleId: String,
    currentReceiptId: String,
    currentDate: String,
    currentOdoKm: Double = 0.0
): Receipt? {
    if (vehicleId.isBlank()) return null
    return allReceipts
        .filter {
            it.parsedType == ReceiptType.GAS &&
                it.vehicleId == vehicleId &&
                it.odometer > 0.0 &&
                it.id != currentReceiptId &&
                (it.purchaseDate > currentDate ||
                    (it.purchaseDate == currentDate && currentOdoKm > 0.0 && it.odometerKm > currentOdoKm))
        }
        .sortedWith(
            compareBy<Receipt> { it.purchaseDate }
                .thenBy { it.odometerKm }
        )
        .firstOrNull()
}

fun computeVehicleStats(vehicle: Vehicle, allReceipts: List<Receipt>): VehicleFuelStats {
    val carReceipts = allReceipts
        .filter { it.parsedType == ReceiptType.GAS && it.vehicleId == vehicle.id }
        .sortedWith(
            compareBy<Receipt> { it.purchaseDate }
                .thenBy { it.odometerKm }
                .thenBy { it.createdAt?.seconds ?: 0L }
        )

    val totalCost = carReceipts.sumOf { it.total }
    val totalLiters = carReceipts.sumOf { it.volumeInLiters }
    val totalGallons = carReceipts.sumOf { it.volumeInGallons }

    val validPricesPerLiter = carReceipts.map { it.normalizedPricePerLiter }.filter { it > 0.0 }
    val avgPpl = if (validPricesPerLiter.isNotEmpty()) validPricesPerLiter.average() else 0.0
    val avgPpg = avgPpl * LITERS_PER_US_GALLON

    // Hybrid calculation: supports manual trip distance on each receipt, odometer deltas, or both without double-counting
    var lastOdoKm: Double? = null
    var distKm = 0.0
    var effDistKm = 0.0
    var effLiters = 0.0

    for (r in carReceipts) {
        val manualKm = r.distanceTraveledKm
        val currentOdoKm = r.odometerKm
        val stepKm = when {
            manualKm > 0.0 -> manualKm
            currentOdoKm > 0.0 && lastOdoKm != null && currentOdoKm > lastOdoKm -> currentOdoKm - lastOdoKm
            else -> 0.0
        }
        if (stepKm > 0.0) {
            distKm += stepKm
            if (r.volumeInLiters > 0.0) {
                effDistKm += stepKm
                effLiters += r.volumeInLiters
            }
        }
        lastOdoKm = when {
            currentOdoKm > 0.0 -> currentOdoKm
            manualKm > 0.0 && lastOdoKm != null -> lastOdoKm + manualKm
            else -> lastOdoKm
        }
    }

    val effDistMi = effDistKm / KM_PER_MILE
    val effGallons = effLiters / LITERS_PER_US_GALLON
    val lPer100 = if (effDistKm > 0.0 && effLiters > 0.0) (effLiters / effDistKm) * 100.0 else 0.0
    val mpg = if (effDistMi > 0.0 && effGallons > 0.0) effDistMi / effGallons else 0.0

    return VehicleFuelStats(
        vehicle = vehicle,
        fillUpCount = carReceipts.size,
        totalGasCost = totalCost,
        totalDistanceKm = distKm,
        totalDistanceMiles = distKm / KM_PER_MILE,
        totalLiters = totalLiters,
        totalGallons = totalGallons,
        avgPricePerLiter = avgPpl,
        avgPricePerGallon = avgPpg,
        litersPer100Km = lPer100,
        mpg = mpg,
        receipts = carReceipts.reversed()
    )
}

fun sanitizeCardLast4(raw: String?): String {
    val digits = raw.orEmpty().filter(Char::isDigit)
    return if (digits.length == 4) digits else ""
}

fun sanitizeVehicleYear(raw: Long): Long =
    if (raw in 1900L..2100L) raw else 0L

fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

private val ISO_DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
private val SLASH_OR_DASH_DATE_REGEX = Regex("^([0-9]{1,2})[/\\-]([0-9]{1,2})[/\\-]([0-9]{2,4})$")
private val TEXT_MONTH_PATTERNS = listOf(
    "MMM d, yyyy",
    "MMMM d, yyyy",
    "MMM d yyyy",
    "MMMM d yyyy",
    "d MMM yyyy",
    "d MMMM yyyy",
    "d-MMM-yyyy",
    "d/MMM/yyyy"
)

private fun isValidCalendarDate(year: Int, month: Int, day: Int): Boolean {
    if (year !in 1990..2100 || month !in 1..12 || day !in 1..31) return false
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val candidate = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    return try {
        sdf.parse(candidate) != null
    } catch (_: Exception) {
        false
    }
}

private fun parseFlexibleIsoDate(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    if (ISO_DATE_REGEX.matches(trimmed)) {
        val y = trimmed.substring(0, 4).toIntOrNull() ?: 0
        val m = trimmed.substring(5, 7).toIntOrNull() ?: 0
        val d = trimmed.substring(8, 10).toIntOrNull() ?: 0
        if (isValidCalendarDate(y, m, d)) return trimmed
    }
    val numeric = SLASH_OR_DASH_DATE_REGEX.matchEntire(trimmed)
    if (numeric != null) {
        val p1 = numeric.groupValues[1].toIntOrNull() ?: 0
        val p2 = numeric.groupValues[2].toIntOrNull() ?: 0
        val rawYear = numeric.groupValues[3].toIntOrNull() ?: 0
        val year = if (rawYear in 0..99) 2000 + rawYear else rawYear
        val (month, day) = when {
            p1 > 12 && p2 in 1..12 -> p2 to p1 // Unambiguously DD/MM/YYYY
            p2 > 12 && p1 in 1..12 -> p1 to p2 // Unambiguously MM/DD/YYYY
            else -> p1 to p2
        }
        if (isValidCalendarDate(year, month, day)) {
            return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
        }
    }
    val normalizedText = trimmed.replace(Regex("\\s+"), " ").replace(",", ", ").replace(Regex(",\\s+"), ", ")
    for (pattern in TEXT_MONTH_PATTERNS) {
        try {
            val parser = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
            val parsed = parser.parse(normalizedText) ?: parser.parse(trimmed)
            if (parsed != null) {
                return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(parsed)
            }
        } catch (_: Exception) {
            // Try next pattern
        }
    }
    return ""
}

fun sanitizeIsoDate(raw: String?): String = parseFlexibleIsoDate(raw).ifBlank { todayIsoDate() }

fun sanitizeOptionalIsoDate(raw: String?): String = parseFlexibleIsoDate(raw)

fun computeWarrantyExpiryDate(purchaseDateIso: String, months: Int): String {
    if (months <= 0) return ""
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val base = sdf.parse(sanitizeIsoDate(purchaseDateIso)) ?: return ""
        val cal = Calendar.getInstance(Locale.US).apply {
            time = base
            add(Calendar.MONTH, months.coerceIn(1, 1200))
        }
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    } catch (_: Exception) {
        ""
    }
}

fun daysUntilWarrantyExpiry(expiryIso: String, todayIso: String = todayIsoDate()): Long? {
    val clean = sanitizeOptionalIsoDate(expiryIso)
    if (clean.isEmpty()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val expiryMs = sdf.parse(clean)?.time ?: return null
        val todayMs = sdf.parse(sanitizeIsoDate(todayIso))?.time ?: return null
        (expiryMs - todayMs) / (24L * 60L * 60L * 1000L)
    } catch (_: Exception) {
        null
    }
}

fun evaluateWarrantyStatus(receipt: Receipt, todayIso: String = todayIsoDate()): WarrantyStatus {
    if (receipt.warrantyLifetime) return WarrantyStatus.LIFETIME
    val effectiveExpiry = receipt.warrantyExpiryDate.ifBlank {
        computeWarrantyExpiryDate(receipt.purchaseDate, receipt.warrantyMonths)
    }
    val daysLeft = daysUntilWarrantyExpiry(effectiveExpiry, todayIso) ?: return WarrantyStatus.ACTIVE
    return when {
        daysLeft < 0L -> WarrantyStatus.EXPIRED
        daysLeft <= WARRANTY_EXPIRING_SOON_DAYS -> WarrantyStatus.EXPIRING_SOON
        else -> WarrantyStatus.ACTIVE
    }
}

fun formatWarrantyTerm(months: Int, isLifetime: Boolean): String {
    if (isLifetime) return "Lifetime"
    if (months <= 0) return "No term set"
    val years = months / 12
    val remMonths = months % 12
    return buildString {
        if (years > 0) {
            append(if (years == 1) "1 yr" else "$years yrs")
        }
        if (remMonths > 0) {
            if (isNotEmpty()) append(" ")
            append(if (remMonths == 1) "1 mo" else "$remMonths mos")
        }
    }
}

fun Double.roundCurrency(decimals: Int = 2): Double {
    if (this.isNaN() || this.isInfinite()) return 0.0
    val factor = 10.0.pow(decimals.toDouble())
    return (this * factor).roundToLong() / factor
}

fun formatCurrency(value: Double): String {
    val fmt = NumberFormat.getCurrencyInstance(Locale.US)
    return fmt.format(if (value.isNaN() || value.isInfinite()) 0.0 else value)
}

fun formatFuelPrice(value: Double, unit: FuelUnit = FuelUnit.GAL): String {
    if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
    return String.format(Locale.US, "$%.3f/%s", value, unit.shortLabel)
}

fun formatFuelVolume(value: Double, unit: FuelUnit = FuelUnit.GAL): String {
    if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
    return String.format(Locale.US, "%.2f %s", value, unit.shortLabel)
}

fun formatGallons(value: Double): String {
    if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
    return String.format(Locale.US, "%.2f gal", value)
}

fun formatDistance(value: Double, unit: DistanceUnit): String {
    if (value <= 0.0 || value.isNaN() || value.isInfinite()) return "—"
    val hasTenth = kotlin.math.abs(value - value.roundToLong()) >= 0.05
    return if (hasTenth) {
        String.format(Locale.US, "%,.1f %s", value, unit.shortLabel)
    } else {
        String.format(Locale.US, "%,.0f %s", value, unit.shortLabel)
    }
}

fun formatDisplayDate(isoDate: String): String = try {
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(isoDate)
    if (parsed != null) SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed) else isoDate
} catch (_: Exception) {
    isoDate
}

fun formatMonthLabel(yearMonth: String): String = try {
    val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(yearMonth)
    if (parsed != null) SimpleDateFormat("MMM", Locale.US).format(parsed) else yearMonth
} catch (_: Exception) {
    yearMonth
}

fun formatMonthYearLabel(yearMonth: String): String = try {
    val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(yearMonth)
    if (parsed != null) SimpleDateFormat("MMM yyyy", Locale.US).format(parsed) else yearMonth
} catch (_: Exception) {
    yearMonth
}
