package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "DirectGeminiClient"
private const val GEMINI_API_HOST = "generativelanguage.googleapis.com"
private val DEFAULT_DIRECT_MODELS = listOf(
    "gemini-3.8-flash",
    "gemini-4-hydrogen",
    "gemini-3.5-flash-lite",
    "gemini-2.5-flash",
    "gemini-2.5-flash-lite"
)
private val EXCLUDED_DISCOVERY_KEYWORDS = listOf(
    "embedding",
    "imagen",
    "image",
    "veo",
    "tts",
    "audio",
    "live",
    "robotics",
    "computer-use",
    "deep-research",
    "nano-banana",
    "aqa",
    "learnlm"
)
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 35_000

/**
 * Lightweight HTTPS client for calling the Gemini Developer API directly with an
 * end-user-supplied API key (sent via the `x-goog-api-key` header, never in the URL).
 */
internal object DirectGeminiClient {

    @Volatile
    private var lastWorkingModel: String? = null

    suspend fun generateReceiptJson(
        apiKey: String,
        systemPrompt: String,
        userText: String,
        bitmap: Bitmap? = null
    ): String = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        require(cleanKey.isNotEmpty()) { "API key is empty." }

        val requestBody = buildRequestBody(systemPrompt, userText, bitmap)
        val initialModels = buildList {
            lastWorkingModel?.let { add(it) }
            addAll(DEFAULT_DIRECT_MODELS)
        }.distinct()

        val attempted = mutableSetOf<String>()
        var lastError: Exception? = null
        var sawModelNotFound = false

        suspend fun tryModels(candidates: List<String>): String? {
            for (model in candidates) {
                if (!attempted.add(model)) continue
                try {
                    val result = executeRequest(cleanKey, model, requestBody)
                    lastWorkingModel = model
                    return result
                } catch (e: CancellationException) {
                    throw e
                } catch (e: DirectGeminiApiException) {
                    lastError = e
                    if (model == lastWorkingModel) {
                        lastWorkingModel = null
                    }
                    if (e.isModelUnavailable) {
                        sawModelNotFound = true
                        Log.w(TAG, "Direct Gemini model $model unavailable (HTTP ${e.statusCode}); trying next")
                        continue
                    }
                    if (e.isTransient) {
                        Log.w(TAG, "Direct Gemini model $model failed with HTTP ${e.statusCode}; trying next")
                        continue
                    }
                    throw e
                } catch (e: IOException) {
                    lastError = e
                    Log.w(TAG, "Direct Gemini model $model hit network error; trying next", e)
                }
            }
            return null
        }

        tryModels(initialModels)?.let { return@withContext it }

        if (sawModelNotFound) {
            val discovered = discoverCompatibleModels(cleanKey).filterNot { it in attempted }.take(4)
            if (discovered.isNotEmpty()) {
                Log.i(TAG, "Trying discovered Gemini models for user key: $discovered")
                tryModels(discovered)?.let { return@withContext it }
            }
        }

        val finalError = lastError
        if (finalError is IOException) {
            throw IOException("Network error contacting Gemini API with your key. Please check your connection.")
        }
        throw finalError ?: IllegalStateException("Failed to analyze receipt with your Gemini API key.")
    }

    private fun discoverCompatibleModels(apiKey: String): List<String> {
        return try {
            val url = URL("https://$GEMINI_API_HOST/v1beta/models?pageSize=100")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = CONNECT_TIMEOUT_MS
                setRequestProperty("x-goog-api-key", apiKey)
            }
            try {
                if (conn.responseCode !in 200..299) return emptyList()
                val body = conn.inputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val modelsArray = JSONObject(body).optJSONArray("models") ?: return emptyList()
                val candidates = mutableListOf<String>()
                for (i in 0 until modelsArray.length()) {
                    val obj = modelsArray.optJSONObject(i) ?: continue
                    val rawName = obj.optString("name", "")
                    val modelId = rawName.removePrefix("models/").trim()
                    if (!modelId.startsWith("gemini-", ignoreCase = true)) continue
                    val lower = modelId.lowercase()
                    if (EXCLUDED_DISCOVERY_KEYWORDS.any { it in lower }) continue
                    val methods = obj.optJSONArray("supportedGenerationMethods") ?: continue
                    val supportsGenerate = (0 until methods.length()).any { idx ->
                        methods.optString(idx) == "generateContent"
                    }
                    if (supportsGenerate) {
                        candidates.add(modelId)
                    }
                }
                candidates.sortedWith(
                    compareByDescending<String> { "flash" in it.lowercase() && "lite" !in it.lowercase() }
                        .thenByDescending { "flash" in it.lowercase() }
                        .thenByDescending { "hydrogen" in it.lowercase() }
                        .thenByDescending { it }
                )
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to discover available Gemini models", e)
            emptyList()
        }
    }

    private fun executeRequest(apiKey: String, model: String, payload: String): String {
        val url = URL("https://$GEMINI_API_HOST/v1beta/models/$model:generateContent")
        require(url.protocol == "https" && url.host == GEMINI_API_HOST) {
            "Invalid Gemini API endpoint."
        }
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        return try {
            conn.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            }
            val statusCode = conn.responseCode
            val responseStream = if (statusCode in 200..299) conn.inputStream else conn.errorStream
            val bodyText = responseStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                throw mapHttpError(statusCode, model, bodyText)
            }
            extractCandidateText(bodyText)
        } finally {
            conn.disconnect()
        }
    }

    private fun mapHttpError(statusCode: Int, model: String, bodyText: String): DirectGeminiApiException {
        val apiMessage = try {
            JSONObject(bodyText).optJSONObject("error")?.optString("message", "").orEmpty()
        } catch (_: Exception) {
            ""
        }
        val isKeyIssue = statusCode == 401 || statusCode == 403 ||
            (statusCode == 400 && apiMessage.contains("api key", ignoreCase = true))
        val isModelUnavailable = statusCode == 404
        val userMessage = when {
            isKeyIssue -> "Your Gemini API key was rejected. Check or update it in Settings & About."
            statusCode == 429 -> "Your Gemini API key hit its rate limit or quota. Please try again later."
            statusCode == 404 -> "The Gemini model ($model) is unavailable for this API key."
            statusCode in 500..599 -> "Gemini service is temporarily unavailable. Please try again."
            else -> apiMessage.takeIf { it.isNotBlank() }?.let { "Gemini API error ($statusCode): $it" }
                ?: "Gemini API request failed (HTTP $statusCode). Check your API key in Settings & About."
        }
        val isTransient = statusCode == 429 || statusCode in 500..599
        return DirectGeminiApiException(statusCode, isTransient, isModelUnavailable, userMessage)
    }

    private fun extractCandidateText(bodyText: String): String {
        val root = JSONObject(bodyText)
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            throw IllegalStateException("AI returned no result for this receipt. Please try a clearer photo.")
        }
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
        val text = buildString {
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val piece = parts.optJSONObject(i)?.optString("text", "").orEmpty()
                    if (piece.isNotEmpty()) append(piece)
                }
            }
        }
        if (text.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try a clearer receipt photo.")
        }
        return text
    }

    private fun buildRequestBody(
        systemPrompt: String,
        userText: String,
        bitmap: Bitmap?
    ): String {
        val parts = JSONArray()
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            val imageB64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
            parts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", imageB64)
                )
            )
        }
        parts.put(JSONObject().put("text", userText))

        val generationConfig = JSONObject()
            .put("response_mime_type", "application/json")
            .put("response_schema", buildReceiptJsonSchema())
            .put("max_output_tokens", 8192)

        return JSONObject()
            .put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            .put(
                "contents",
                JSONArray().put(JSONObject().put("role", "user").put("parts", parts))
            )
            .put("generation_config", generationConfig)
            .toString()
    }

    private fun buildReceiptJsonSchema(): JSONObject {
        val lineItemProps = JSONObject()
            .put("name", schemaString("Clean item name from the receipt"))
            .put("quantity", schemaNumber("Quantity or weight purchased (default 1.0)"))
            .put("unitPrice", schemaNumber("Unit price per item or weight unit"))
            .put("lineTotal", schemaNumber("Total line price"))
            .put("itemCategory", schemaString("Produce, Dairy, Meat & Deli, Bakery, Pantry, Beverages, Frozen, Snacks, Household, or Other"))

        val lineItemsSchema = JSONObject()
            .put("type", "ARRAY")
            .put("description", "Line items extracted from the receipt")
            .put(
                "items",
                JSONObject()
                    .put("type", "OBJECT")
                    .put("properties", lineItemProps)
            )

        val props = JSONObject()
            .put("receiptType", schemaEnum(listOf("GAS", "GROCERY", "TRANSIT", "PRESCRIPTION", "WARRANTY", "MISC"), "Receipt category"))
            .put("customCategory", schemaString("Short 1-2 word category label when receiptType is MISC, else empty string"))
            .put("prescriptionCategory", schemaEnum(listOf("PHARMACY", "EYE_CARE", "NONE"), "PHARMACY for pharmacy Rx, EYE_CARE for optometrists/eye exams/contacts/glasses/optical payment slips, or NONE for non-prescription receipts"))
            .put("warrantyProduct", schemaString("Product or item name covered by warranty, else empty string"))
            .put("warrantySerial", schemaString("Serial or model number on warranty receipt, else empty string"))
            .put("warrantyMonths", JSONObject().put("type", "INTEGER").put("description", "Warranty duration in months, or 0 if lifetime/absent"))
            .put("warrantyLifetime", JSONObject().put("type", "BOOLEAN").put("description", "True only if lifetime warranty is explicitly listed"))
            .put("warrantyExpiryDate", schemaString("Warranty expiry date in YYYY-MM-DD format if visible or derivable, else empty string"))
            .put("merchantName", schemaString("Store, clinic, pharmacy, or gas station name"))
            .put("merchantAddress", schemaString("Optional store/clinic/station address"))
            .put("region", schemaString("City or region from receipt header/address"))
            .put("provinceState", schemaString("Province or state code/name"))
            .put("country", schemaString("Country name e.g. Canada or USA"))
            .put("purchaseDate", schemaString("Purchase date strictly as YYYY-MM-DD (convert DD/MM/YYYY day-first invoices accurately)"))
            .put("subtotal", schemaNumber("Net subtotal before tax (after discounts/savings)"))
            .put("tax", schemaNumber("Sales tax / GST / HST / PST amount"))
            .put("total", schemaNumber("Final total charged"))
            .put("paymentMethod", schemaString("Payment network or type"))
            .put("cardLast4", schemaString("Exactly 4 trailing card digits if visible, else empty string"))
            .put("fuelUnit", schemaEnum(listOf("GAL", "L"), "L for liters or GAL for gallons"))
            .put("distanceUnit", schemaEnum(listOf("MI", "KM"), "KM or MI"))
            .put("fuelVolume", schemaNumber("Total fuel volume in fuelUnit (0 for non-gas)"))
            .put("pricePerUnit", schemaNumber("Fuel price per liter or gallon in fuelUnit"))
            .put("fuelGrade", schemaString("Fuel grade like Regular 87 or Diesel"))
            .put("odometer", schemaNumber("Total lifetime dashboard odometer reading. 0 if absent."))
            .put("distanceTraveled", schemaNumber("Trip meter or manual distance since last fill-up. 0 if absent."))
            .put("notes", schemaString("Concise semicolon-separated metadata (Invoice #, Rx #, optometrist/provider, patient, savings, insurance benefits, balance, or Ref#/Auth#/Order#)"))
            .put("lineItems", lineItemsSchema)

        return JSONObject()
            .put("type", "OBJECT")
            .put("properties", props)
    }

    private fun schemaString(description: String): JSONObject =
        JSONObject().put("type", "STRING").put("description", description)

    private fun schemaNumber(description: String): JSONObject =
        JSONObject().put("type", "NUMBER").put("description", description)

    private fun schemaEnum(values: List<String>, description: String): JSONObject =
        JSONObject()
            .put("type", "STRING")
            .put("description", description)
            .put("enum", JSONArray(values))
}

internal class DirectGeminiApiException(
    val statusCode: Int,
    val isTransient: Boolean,
    val isModelUnavailable: Boolean,
    message: String
) : Exception(message)
