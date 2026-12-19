package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.example.data.DistanceUnit
import com.example.data.FuelUnit
import com.example.data.GROCERY_CATEGORIES
import com.example.data.LITERS_PER_US_GALLON
import com.example.data.PrescriptionCategory
import com.example.data.Receipt
import com.example.data.ReceiptLineItem
import com.example.data.ReceiptSource
import com.example.data.ReceiptType
import com.example.data.computeWarrantyExpiryDate
import com.example.data.roundCurrency
import com.example.data.sanitizeCardLast4
import com.example.data.sanitizeIsoDate
import com.example.data.sanitizeOptionalIsoDate
import com.example.data.todayIsoDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val TAG = "ReceiptOcrService"
private const val MAX_IMAGE_DIMENSION = 1800
private const val MAX_SAVED_IMAGE_DIMENSION = 1150
private const val MAX_SAVED_IMAGE_BYTES = 450_000

private val EYE_CARE_KEYWORDS_REGEX = Regex(
    "\\b(optometr\\w*|ophthalm\\w*|optical|eye\\s*(?:care|doctor|clinic|exam|center|centre)|eyewear|eyeglasses?|prescription\\s*glasses|contact\\s*lens(?:es)?|vision\\s*(?:care|center|clinic|works)|doctors?\\s*of\\s*optometry|lenscrafters|pearle\\s*vision|warby\\s*parker|bailey\\s*nelson|bifocal|progressive\\s*lens\\w*|spherical|toric|multifocal|astigmatism)\\b",
    RegexOption.IGNORE_CASE
)
private val GENERIC_EYE_MERCHANT_REGEX = Regex(
    "\\b(eye|optic\\w*|optom\\w*|vision|glasses|eyewear|doctors?)\\b",
    RegexOption.IGNORE_CASE
)

private fun JSONObject.optCleanString(key: String, default: String = ""): String {
    if (!has(key) || isNull(key)) return default
    val value = optString(key, default).trim()
    return if (value.equals("null", ignoreCase = true)) default else value
}

private fun looksLikeEyeCare(
    merchantName: String,
    notes: String,
    items: List<ReceiptLineItem>,
    rawType: ReceiptType
): Boolean {
    val combined = buildString {
        append(merchantName).append(' ')
        append(notes).append(' ')
        items.forEach { append(it.name).append(' ') }
    }
    if (EYE_CARE_KEYWORDS_REGEX.containsMatchIn(combined)) return true
    if (rawType == ReceiptType.PRESCRIPTION && GENERIC_EYE_MERCHANT_REGEX.containsMatchIn(merchantName)) return true
    return false
}

private const val RECEIPT_EXTRACTION_PROMPT = """
You are an expert OCR receipt analyzer specializing in GAS (fuel station), GROCERY, TRANSIT (public transit, ferry, taxi), PRESCRIPTION (pharmacy Rx and eye care/vision invoices or payment slips for taxes), WARRANTY (product warranty, protection plan, and durable-goods purchase receipts worth keeping for warranty coverage), and MISC (all other purchases) receipts from Canada, USA, and worldwide.
Carefully read every visible character on the receipt, invoice, or card terminal slip and extract structured fields.

Rules:
- Classify receiptType as:
  - "GAS" if it is a fuel/gas station purchase (gasoline, diesel, E85, liters, gallons, PPG, $/L, pump).
  - "TRANSIT" if it is public transit or passenger transportation including TransLink, Compass Card, SkyTrain, SeaBus, West Coast Express, bus fare/pass, BC Ferries, ferry ticket/vehicle reservation, taxi/cab, ride-hail (Uber, Lyft), streetcar, subway, or commuter rail.
  - "PRESCRIPTION" if it is either:
    (a) a pharmacy prescription / Rx receipt showing Rx number, DIN, dispensing fee, medication/drug name, pharmacist/prescriber, or prescription co-pay (e.g., drugstore or pharmacy Rx), OR
    (b) an eye care / vision invoice, receipt, OR card terminal payment slip from an optometrist, Doctors of Optometry, ophthalmologist, eye doctor, eye clinic, or optical shop covering eye exams, contact lenses (spherical, toric, multifocal, annual supply, boxes), prescription glasses, frames, lenses, coatings, or vision care (e.g., LensCrafters, Pearle Vision, Costco Optical, Warby Parker, Bailey Nelson, optometry clinic).
    Note: general drugstore snacks/cosmetics without prescription or vision details belong in GROCERY or MISC.
  - "WARRANTY" if the receipt explicitly lists a warranty, extended warranty, protection plan, AppleCare, guarantee, or serial number for a durable product/appliance/electronics/furniture/tool purchase.
  - "GROCERY" if it is a supermarket, grocery store, or food/household market purchase.
  - "MISC" if it does not clearly fit GAS, GROCERY, TRANSIT, PRESCRIPTION, or WARRANTY (e.g., restaurants/dining, clothing, pet care, home repair consumables, gifts).
- If receiptType is "PRESCRIPTION", set prescriptionCategory to:
  - "EYE_CARE" for optometrists, Doctors of Optometry, eye exams, ophthalmologists, contact lenses, eyeglasses, frames, prescription sunglasses, optical stores, or payment slips from an eye clinic.
  - "PHARMACY" for pharmacy/drugstore medications and Rx prescriptions.
  Otherwise set prescriptionCategory to "NONE".
- If receiptType is "WARRANTY", extract:
  - warrantyProduct: concise product/item name covered by the warranty, else "".
  - warrantySerial: serial number, model number, or IMEI if printed, else "".
  - warrantyLifetime: true ONLY if the receipt explicitly says lifetime warranty, else false.
  - warrantyMonths: warranty duration in months (e.g. 1 year = 12, 2 years = 24, 5 years = 60, 10 years = 120). Set 0 if lifetime or unspecified.
  - warrantyExpiryDate: YYYY-MM-DD expiration date if explicitly printed or calculated from purchaseDate + warrantyMonths, else "".
  Otherwise set warrantyProduct/warrantySerial/warrantyExpiryDate to "", warrantyMonths to 0, and warrantyLifetime to false.
- If receiptType is "MISC", set customCategory to a concise 1-2 word category label (e.g. "Hardware", "Dining", "Clothing", "Electronics", "Pet Care", "Home Repair", "Gifts", "Auto Parts"); otherwise set customCategory to "".
- Extract merchantName (store/station/pharmacy/clinic/transit brand name, concise and clean, e.g. "Real Canadian Superstore", "Petro-Canada", "TransLink", "BC Ferries", "Costco Optical", "Best Buy").
- Extract merchantAddress concisely if visible, else "".
- Extract location fields from the address or header if visible:
  - region: city or metro area, else "".
  - provinceState: province/state abbreviation or name (e.g. "ON", "BC", "AB", "TX", "CA"), else "".
  - country: country name (e.g. "Canada", "USA") — infer from province/state/postal code/GST/HST/currency clues if unmistakable, else "".
- Extract purchaseDate strictly as YYYY-MM-DD. Watch carefully for Canadian/UK/international invoices formatted DD/MM/YYYY (day first, e.g. 30/10/2026 = 2026-10-30). If year is 2 digits assume 20xx. If completely unreadable, return "".
- Extract subtotal, tax, and total as numeric values (no $ symbol).
  - For invoices showing AMT / SAVINGS / TOTAL (or Discounts / Benefits): use the net subtotal after discounts for subtotal (so subtotal + tax == total), and record the pre-discount amount, savings/discount, insurance BENEFITS, payments, and outstanding balance in notes.
  - For card terminal transaction slips showing only a single "Amount" line (no subtotal or tax printed), set tax to 0.0, subtotal to that amount, and total to that amount.
  - If subtotal is absent, infer total - tax.
- Extract paymentMethod briefly (e.g. "Visa", "Mastercard", "Amex", "Debit", "Interac", "Cash", "Apple Pay") or "".
- Extract cardLast4 as ONLY the last 4 digits of the payment card if visible (e.g. "4242"), else "". Never include masked stars or letters.
- For GAS receipts:
  - fuelUnit: "L" if liters/litres shown (e.g. L, LTR, $/L), otherwise "GAL".
  - distanceUnit: "KM" if fuelUnit is "L" or km is shown, otherwise "MI".
  - fuelVolume: total fuel volume pumped in fuelUnit (liters or gallons).
  - pricePerUnit: unit price per liter or per gallon in fuelUnit.
  - fuelGrade: e.g. "Regular 87", "Midgrade 89", "Premium 91", "Premium 93", "Diesel", or "".
  - odometer: cumulative lifetime vehicle dashboard odometer reading (usually 5-7 digits, or explicitly labeled "ODO"/"Odometer"), up to 0.1 decimal place. NEVER put a trip meter or handwritten distance since last fill-up in odometer. Return 0.0 if no total odometer reading is shown.
  - distanceTraveled: trip meter reading or manual distance traveled since last fill-up (usually 2-4 digits, often handwritten near the top or margin of a gas receipt or labeled "Trip"/"Dist"/"Trip A"), up to 0.1 decimal place. If only a single fill-up/trip distance is written without an ODO label, put it in distanceTraveled and leave odometer as 0.0. Never copy the same number into both odometer and distanceTraveled.
- For GROCERY receipts: extract each purchased line item into lineItems with name (clean readable product name), quantity (numeric, default 1.0), unitPrice, lineTotal, and itemCategory (one of: Produce, Dairy, Meat & Deli, Bakery, Pantry, Beverages, Frozen, Snacks, Household, Other). Skip discount/subtotal/tax lines unless item-specific.
- For OPTOMETRY / EYE CARE INVOICES with grouped pricing tables (columns like ITEM, DESCRIPTION, PRICE, QTY, AMT, SAVINGS, TOTAL, TAX):
  - Often individual product/service rows (such as Contact Lens rows for left/right eye, frames, lenses, or annual supply discount rows) leave PRICE/TOTAL blank and only print a single group subtotal row (e.g., "Contact Lens Total") with AMT, SAVINGS, and net TOTAL.
  - Do NOT drop unpriced rows and do NOT invent individual unit prices that are not printed.
  - Either combine identical unpriced rows with their net group total (e.g. name: "Contact Lens - [Product Description]", quantity: total boxes/units, lineTotal: net group TOTAL after savings), OR keep distinct items with unitPrice=0 and lineTotal=0 and include the group net total once so lineTotals never double-count.
  - Do NOT create negative lineTotal entries for discount/savings/benefit rows; instead summarize savings, discounts, and insurance benefits concisely inside notes.
- For TRANSIT, PRESCRIPTION, WARRANTY, and MISC receipts: set fuelVolume, pricePerUnit, odometer, and distanceTraveled to 0.0; extract itemized medications/eye-care services/products/fares/items into lineItems if clearly itemized (category "Other").
- For notes, keep concise semicolon-separated details (up to 400 characters):
  - PRESCRIPTION (PHARMACY): Rx #, medication name, patient, dispensing fee, insurance/tax year.
  - PRESCRIPTION (EYE_CARE): Invoice #, Date of Service, Optometrist/Provider, Patient/Order For, Savings/Discounts, Insurance Benefits, Balance Due, or Ref#/Auth#/Order# if it is a card terminal slip.
  - WARRANTY: protection plan or coverage terms.
  - TRANSIT: route, zone, or ferry sailing.
- Never fabricate items or prices not present on the receipt.
"""

class ReceiptOcrService(
    private val apiKeyStore: UserApiKeyStore? = null
) {

    fun hasCustomApiKey(): Boolean = apiKeyStore?.hasApiKey() == true

    fun getCustomApiKeyPreview(): String? = apiKeyStore?.getMaskedPreview()

    fun saveCustomApiKey(rawKey: String): Boolean = apiKeyStore?.saveApiKey(rawKey) ?: false

    fun clearCustomApiKey() {
        apiKeyStore?.clearApiKey()
    }

    suspend fun analyzeReceiptImage(context: Context, imageUri: Uri): Receipt {
        val userKey = apiKeyStore?.getApiKey()
        if (userKey.isNullOrBlank()) {
            throw IllegalStateException("Add your Gemini API key in Settings & About to scan receipts with AI.")
        }

        val bitmap = withContext(Dispatchers.IO) {
            decodeScaledBitmap(context, imageUri)
        } ?: throw IllegalArgumentException("Could not read the selected image. Please try another photo.")

        val userPrompt = "Analyze this receipt, invoice, or payment slip image and extract all structured fields including eye-care/optometry details, grouped line items, card last 4 digits, DD/MM/YYYY or YYYY-MM-DD dates, fuel units (L or GAL), and location (region/provinceState/country). Today's date is ${todayIsoDate()}."
        return try {
            val jsonString = DirectGeminiClient.generateReceiptJson(
                apiKey = userKey,
                systemPrompt = RECEIPT_EXTRACTION_PROMPT,
                userText = userPrompt,
                bitmap = bitmap
            )
            parseReceiptJson(jsonString)
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun analyzeReceiptText(rawText: String): Receipt {
        require(rawText.isNotBlank()) { "Please paste receipt text first." }
        val userKey = apiKeyStore?.getApiKey()
        if (userKey.isNullOrBlank()) {
            throw IllegalStateException("Add your Gemini API key in Settings & About to extract receipt text with AI.")
        }
        val userPrompt = "Analyze the following raw receipt text and extract all structured fields including card last 4 digits, fuel units (L or GAL), and location. Today's date is ${todayIsoDate()}.\n\n$rawText"
        val jsonString = DirectGeminiClient.generateReceiptJson(
            apiKey = userKey,
            systemPrompt = RECEIPT_EXTRACTION_PROMPT,
            userText = userPrompt,
            bitmap = null
        )
        return parseReceiptJson(jsonString)
    }

    private fun parseReceiptJson(jsonString: String): Receipt {
        val json = JSONObject(jsonString)
        val rawType = ReceiptType.fromWire(json.optCleanString("receiptType", "GROCERY"))
        val rawMerchant = json.optCleanString("merchantName", "")
        val rawNotes = json.optCleanString("notes", "")
        val rawRxCat = json.optCleanString("prescriptionCategory", "")

        val itemsArray = json.optJSONArray("lineItems")
        val items = mutableListOf<ReceiptLineItem>()
        val discountNotes = mutableListOf<String>()
        if (itemsArray != null) {
            for (i in 0 until minOf(itemsArray.length(), 100)) {
                val obj = itemsArray.optJSONObject(i) ?: continue
                val name = obj.optCleanString("name", "").take(120)
                if (name.isBlank()) continue
                val qty = obj.optDouble("quantity", 1.0).let { if (it.isNaN() || it <= 0) 1.0 else it }.roundCurrency(3)
                val rawUnit = obj.optDouble("unitPrice", 0.0).let { if (it.isNaN()) 0.0 else it }
                val rawLineTotal = obj.optDouble("lineTotal", 0.0).let { if (it.isNaN()) 0.0 else it }
                if (rawLineTotal < 0.0 || rawUnit < 0.0) {
                    val amount = if (rawLineTotal < 0.0) rawLineTotal else rawUnit * qty
                    discountNotes.add("$name (${String.format(java.util.Locale.US, "%.2f", amount)})")
                    continue
                }
                val unit = rawUnit.roundCurrency(3)
                val lineTotalRaw = rawLineTotal.roundCurrency(2)
                val lineTotal = if (lineTotalRaw > 0.0) lineTotalRaw else (qty * unit).roundCurrency(2)
                val unitResolved = if (unit > 0.0) unit else if (qty > 0.0 && lineTotal > 0.0) (lineTotal / qty).roundCurrency(3) else 0.0
                val rawCat = obj.optCleanString("itemCategory", "Other")
                val category = GROCERY_CATEGORIES.firstOrNull { it.equals(rawCat, ignoreCase = true) } ?: "Other"
                items.add(ReceiptLineItem(name, qty, unitResolved, lineTotal, category))
            }
        }

        val detectedEyeCare = rawRxCat.equals(PrescriptionCategory.EYE_CARE.wireValue, ignoreCase = true) ||
            looksLikeEyeCare(rawMerchant, rawNotes, items, rawType)
        val type = if (detectedEyeCare && (rawType == ReceiptType.MISC || rawType == ReceiptType.GROCERY)) {
            ReceiptType.PRESCRIPTION
        } else {
            rawType
        }
        val prescriptionCategory = when (type) {
            ReceiptType.PRESCRIPTION -> if (detectedEyeCare) {
                PrescriptionCategory.EYE_CARE.wireValue
            } else {
                PrescriptionCategory.fromWire(rawRxCat).wireValue
            }
            else -> ""
        }

        val merchantName = rawMerchant.ifBlank {
            when (type) {
                ReceiptType.GAS -> "Gas Station"
                ReceiptType.TRANSIT -> "Transit Fare"
                ReceiptType.PRESCRIPTION -> {
                    if (prescriptionCategory == PrescriptionCategory.EYE_CARE.wireValue) "Eye Care Clinic" else "Pharmacy"
                }
                ReceiptType.WARRANTY -> "Warranty Item"
                ReceiptType.MISC -> "Merchant"
                ReceiptType.GROCERY -> "Grocery Store"
            }
        }.take(120)
        val customCategory = if (type == ReceiptType.MISC) {
            json.optCleanString("customCategory", "").take(60)
        } else ""

        val date = sanitizeIsoDate(json.optCleanString("purchaseDate", todayIsoDate()))
        val tax = json.optDouble("tax", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.roundCurrency(2)
        val rawTotal = json.optDouble("total", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.roundCurrency(2)
        val rawSubtotal = json.optDouble("subtotal", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.roundCurrency(2)
        val subtotal = if (rawSubtotal > 0.0) rawSubtotal else (rawTotal - tax).coerceAtLeast(0.0).roundCurrency(2)
        val total = if (rawTotal > 0.0) rawTotal else (subtotal + tax).roundCurrency(2)

        val fuelUnit = FuelUnit.fromWire(json.optCleanString("fuelUnit", "GAL"))
        val distUnit = DistanceUnit.fromWire(json.optCleanString("distanceUnit", if (fuelUnit == FuelUnit.L) "KM" else "MI"))
        val fuelVolume = json.optDouble("fuelVolume", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.roundCurrency(3)
        val rawPricePerUnit = json.optDouble("pricePerUnit", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.roundCurrency(3)
        val fuelGrade = json.optCleanString("fuelGrade", "").take(40)
        val rawOdometer = json.optDouble("odometer", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.coerceIn(0.0, 3_000_000.0).roundCurrency(1)
        val distanceTraveled = json.optDouble("distanceTraveled", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it }.coerceIn(0.0, 50_000.0).roundCurrency(1)
        val odometer = if (type == ReceiptType.GAS && rawOdometer > 0.0 && distanceTraveled > 0.0 && rawOdometer == distanceTraveled && rawOdometer < 2_000.0) {
            0.0
        } else {
            rawOdometer
        }
        val cardLast4 = sanitizeCardLast4(json.optCleanString("cardLast4", ""))

        val resolvedSubtotal = if (
            (type == ReceiptType.GROCERY || type == ReceiptType.PRESCRIPTION) &&
            subtotal == 0.0 &&
            items.isNotEmpty()
        ) {
            items.sumOf { it.lineTotal }.roundCurrency(2)
        } else subtotal

        val resolvedTotal = if (total == 0.0) (resolvedSubtotal + tax).roundCurrency(2) else total
        val resolvedPricePerUnit = if (type == ReceiptType.GAS && rawPricePerUnit == 0.0 && fuelVolume > 0.0 && resolvedTotal > 0.0) {
            (resolvedTotal / fuelVolume).roundCurrency(3)
        } else rawPricePerUnit

        val gallonsNormalized = if (type == ReceiptType.GAS) {
            if (fuelUnit == FuelUnit.L) (fuelVolume / LITERS_PER_US_GALLON).roundCurrency(3) else fuelVolume
        } else 0.0
        val ppgNormalized = if (type == ReceiptType.GAS) {
            if (fuelUnit == FuelUnit.L) (resolvedPricePerUnit * LITERS_PER_US_GALLON).roundCurrency(3) else resolvedPricePerUnit
        } else 0.0

        val warrantyLifetime = type == ReceiptType.WARRANTY && json.optBoolean("warrantyLifetime", false)
        val rawWarrantyMonths = json.optInt("warrantyMonths", 0).coerceIn(0, 1200)
        val warrantyMonths = if (type == ReceiptType.WARRANTY && !warrantyLifetime) rawWarrantyMonths else 0
        val rawWarrantyExpiry = sanitizeOptionalIsoDate(json.optCleanString("warrantyExpiryDate", ""))
        val warrantyExpiryDate = if (type == ReceiptType.WARRANTY && !warrantyLifetime) {
            rawWarrantyExpiry.ifBlank { computeWarrantyExpiryDate(date, warrantyMonths) }
        } else ""
        val warrantyProduct = if (type == ReceiptType.WARRANTY) {
            json.optCleanString("warrantyProduct", "").take(120)
        } else ""
        val warrantySerial = if (type == ReceiptType.WARRANTY) {
            json.optCleanString("warrantySerial", "").take(80)
        } else ""

        val combinedNotes = buildList {
            if (rawNotes.isNotBlank()) add(rawNotes)
            if (discountNotes.isNotEmpty()) add("Savings: ${discountNotes.joinToString(", ")}")
        }.joinToString(" • ").take(500)

        return Receipt(
            merchantName = merchantName,
            receiptType = type.wireValue,
            purchaseDate = date,
            subtotal = resolvedSubtotal,
            tax = tax,
            total = resolvedTotal,
            paymentMethod = json.optCleanString("paymentMethod", "").take(60),
            merchantAddress = json.optCleanString("merchantAddress", "").take(200),
            notes = combinedNotes,
            gallons = gallonsNormalized,
            pricePerGallon = ppgNormalized,
            fuelGrade = if (type == ReceiptType.GAS) fuelGrade else "",
            odometer = if (type == ReceiptType.GAS) odometer else 0.0,
            lineItems = items,
            source = ReceiptSource.AI_SCAN.wireValue,
            fuelUnit = fuelUnit.wireValue,
            distanceUnit = distUnit.wireValue,
            fuelVolume = if (type == ReceiptType.GAS) fuelVolume else 0.0,
            pricePerUnit = if (type == ReceiptType.GAS) resolvedPricePerUnit else 0.0,
            cardLast4 = cardLast4,
            region = json.optCleanString("region", "").take(80),
            provinceState = json.optCleanString("provinceState", "").take(60),
            country = json.optCleanString("country", "").take(60),
            distanceTraveled = if (type == ReceiptType.GAS) distanceTraveled else 0.0,
            customCategory = customCategory,
            prescriptionCategory = prescriptionCategory,
            warrantyMonths = warrantyMonths,
            warrantyLifetime = warrantyLifetime,
            warrantyExpiryDate = warrantyExpiryDate,
            warrantyProduct = warrantyProduct,
            warrantySerial = warrantySerial
        )
    }

    suspend fun compressReceiptImage(context: Context, imageUri: Uri): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                val baseBitmap = decodeScaledBitmap(context, imageUri, MAX_SAVED_IMAGE_DIMENSION)
                    ?: return@withContext null
                var result = compressToBudget(baseBitmap, listOf(76, 66, 56, 46, 36))
                if (result.size > MAX_SAVED_IMAGE_BYTES) {
                    val medBitmap = scaleDownBitmap(baseBitmap, 860)
                    result = compressToBudget(medBitmap, listOf(66, 54, 42, 32))
                    if (medBitmap != baseBitmap) medBitmap.recycle()
                }
                if (result.size > MAX_SAVED_IMAGE_BYTES) {
                    val smallBitmap = scaleDownBitmap(baseBitmap, 680)
                    result = compressToBudget(smallBitmap, listOf(50, 38, 28))
                    if (smallBitmap != baseBitmap) smallBitmap.recycle()
                }
                baseBitmap.recycle()
                if (result.size <= MAX_SAVED_IMAGE_BYTES) result else null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to compress receipt photo copy", e)
                null
            }
        }

    private fun compressToBudget(bitmap: Bitmap, qualities: List<Int>): ByteArray {
        val out = ByteArrayOutputStream()
        var latest = ByteArray(0)
        for (q in qualities) {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            latest = out.toByteArray()
            if (latest.size <= MAX_SAVED_IMAGE_BYTES) return latest
        }
        return latest
    }

    private fun scaleDownBitmap(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / longest.toFloat()
        val w = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val h = (bitmap.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun decodeScaledBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = MAX_IMAGE_DIMENSION
    ): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream -> BitmapFactory.decodeStream(stream, null, boundsOpts) }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sampleSize = 1
        while (max(rawW, rawH) / sampleSize > maxDimension * 2) sampleSize *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = try {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        }

        val longest = max(decoded.width, decoded.height)
        if (longest > maxDimension) {
            val scale = maxDimension.toFloat() / longest.toFloat()
            matrix.postScale(scale, scale)
        }

        return if (!matrix.isIdentity) {
            val transformed = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (transformed != decoded) decoded.recycle()
            transformed
        } else decoded
    }
}
