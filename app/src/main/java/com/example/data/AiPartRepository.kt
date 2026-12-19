package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiPartRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiPartRepository {

    private val partSpecSchema = Schema.obj(
        properties = mapOf(
            "partType" to Schema.string(description = "Human readable industrial spare part name"),
            "brand" to Schema.string(description = "Brand or manufacturer e.g. SKF, Delta, Omron, Siemens, Fenner, Janatics"),
            "modelNumber" to Schema.string(description = "Part number or model code e.g. 6205-2RS, VFD022EL43A"),
            "sizeSpec" to Schema.string(description = "Key dimension, voltage, or rating e.g. 25x52x15 mm or 2.2 kW 415V"),
            "category" to Schema.enumeration(
                values = listOf("bearing", "sensor", "belt", "valve", "drive", "plc", "other"),
                description = "Standard part category"
            ),
            "equivalents" to Schema.array(
                items = Schema.string(),
                description = "Up to 4 cross-brand equivalent part codes"
            ),
            "searchSummary" to Schema.string(description = "Short 1-line summary for broadcast"),
            "suggestedPriceInr" to Schema.integer(description = "Typical Indian MIDC dealer price in INR"),
            "confidence" to Schema.enumeration(
                values = listOf("High", "Medium", "Low"),
                description = "Extraction confidence"
            ),
        )
    )

    private val shelfScanSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "partName" to Schema.string(),
                        "category" to Schema.enumeration(
                            values = listOf("bearing", "sensor", "belt", "valve", "drive", "plc", "other")
                        ),
                        "brand" to Schema.string(),
                        "modelNumber" to Schema.string(),
                        "sizeSpec" to Schema.string(),
                        "quantity" to Schema.integer(),
                        "estimatedPriceInr" to Schema.integer(),
                        "confidence" to Schema.enumeration(values = listOf("High", "Medium", "Low")),
                    )
                ),
                description = "List of visible spare parts from the shelf or paper register"
            )
        )
    )

    private fun partSpecConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = partSpecSchema
        maxOutputTokens = 4096
        thinkingConfig = com.google.firebase.ai.type.thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun shelfScanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = shelfScanSchema
        maxOutputTokens = 8192
        thinkingConfig = com.google.firebase.ai.type.thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPartModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = partSpecConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPartModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = partSpecConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryShelfModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = shelfScanConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackShelfModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = shelfScanConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun parsePartRequest(
        noteText: String,
        imageBitmap: Bitmap?,
        langCode: String,
    ): ParsedPartSpec {
        val prompt = buildMultimodalPrompt(
            instruction = """
                You are an industrial maintenance spare-part expert serving MIDC Nagpur (India).
                The engineer may write or speak in English, Hindi, or Marathi (including Hinglish/Romanized terms).
                Extract the spare part type, brand, model/part number, size/rating, category, and up to 4 real cross-brand equivalents (for example 6205 bearing -> FAG 6205-2RSR, NBC 6205-2RS, NSK 6205DDU).
                Estimate a typical Indian dealer price in INR.
                User language context: $langCode.
                Engineer request: ${noteText.ifBlank { "Identify the industrial spare part from this image." }}
            """.trimIndent(),
            bitmap = imageBitmap,
        )
        return streamAndParsePartSpec(prompt)
    }

    suspend fun suggestLotPriceAndSpec(
        noteText: String,
        imageBitmap: Bitmap?,
        condition: String,
    ): ParsedPartSpec {
        val prompt = buildMultimodalPrompt(
            instruction = """
                You are an industrial spare-parts valuation assistant in MIDC Nagpur (India).
                Read the part photo and/or seller description. Extract part details and suggest a fair INR selling price for condition="$condition" (discount used/refurbished parts fairly from dealer baseline).
                Seller input: ${noteText.ifBlank { "Identify part and suggest fair MIDC price." }}
            """.trimIndent(),
            bitmap = imageBitmap,
        )
        return streamAndParsePartSpec(prompt)
    }

    suspend fun scanShelfOrRegister(imageBitmap: Bitmap): List<ShelfScanItem> {
        val prompt = content {
            image(imageBitmap)
            text(
                """
                Read this factory store shelf photo or handwritten spare parts register page.
                Extract every visible industrial spare part as a structured searchable catalog item with best-guess category, brand, model/size, quantity, estimated Indian INR price, and extraction confidence.
                Tolerate messy handwriting because a human storekeeper will confirm each item before saving.
                """.trimIndent()
            )
        }
        val jsonString = runWithFallback(primaryShelfModel, fallbackShelfModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("AI returned an empty shelf scan.")
        val root = JSONObject(jsonString)
        val arr = root.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    ShelfScanItem(
                        partName = obj.optString("partName", "Spare Part").take(120),
                        category = obj.optString("category", "other").lowercase(),
                        brand = obj.optString("brand", "Generic").take(60),
                        modelNumber = obj.optString("modelNumber", "").take(60),
                        sizeSpec = obj.optString("sizeSpec", "").take(60),
                        quantity = obj.optInt("quantity", 1).coerceIn(1, 5000),
                        estimatedPriceInr = obj.optInt("estimatedPriceInr", 450).coerceIn(50, 5_000_000),
                        confidence = obj.optString("confidence", "Medium"),
                        selected = true,
                    )
                )
            }
        }
    }

    private fun buildMultimodalPrompt(instruction: String, bitmap: Bitmap?): Content = content {
        if (bitmap != null) {
            image(bitmap)
        }
        text(instruction)
    }

    private suspend fun streamAndParsePartSpec(prompt: Content): ParsedPartSpec {
        val jsonString = runWithFallback(primaryPartModel, fallbackPartModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buf.append(chunk.text.orEmpty())
            }
            buf.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("AI returned an empty response.")
        val json = JSONObject(jsonString)
        val eqArr = json.optJSONArray("equivalents")
        val equivalents = if (eqArr != null) {
            (0 until eqArr.length()).mapNotNull { idx ->
                eqArr.optString(idx)?.takeIf { it.isNotBlank() }
            }.take(6)
        } else emptyList()

        return ParsedPartSpec(
            partType = json.optString("partType", "Industrial Spare Part").take(120),
            brand = json.optString("brand", "").take(80),
            modelNumber = json.optString("modelNumber", "").take(80),
            sizeSpec = json.optString("sizeSpec", "").take(80),
            category = json.optString("category", "other").lowercase(),
            equivalents = equivalents,
            searchSummary = json.optString("searchSummary", "").take(360),
            suggestedPriceInr = json.optInt("suggestedPriceInr", 450).coerceAtLeast(50),
            confidence = json.optString("confidence", "High"),
        )
    }
}
