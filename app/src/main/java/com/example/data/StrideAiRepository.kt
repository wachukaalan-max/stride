package com.example.data

import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "StrideAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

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
    "deadline exceeded"
)

data class ParsedReceiptData(
    val merchant: String,
    val amountMajor: Double,
    val category: String,
    val txType: String,
    val summary: String
)

data class TtsAudioResult(
    val audioBytes: ByteArray,
    val mimeType: String
)

data class HabitCoachAction(
    val title: String,
    val detail: String,
    val impactTag: String
)

data class HabitCoachRecommendation(
    val headline: String,
    val focusHabit: String,
    val consistencyDiagnosis: String,
    val recommendations: List<HabitCoachAction>,
    val encouragement: String
)

data class RubricCriterionScore(
    val criterion: String,
    val scoreOutOf10: Int,
    val note: String
)

data class DecisionScoreResult(
    val question: String,
    val verdict: String,
    val confidencePercent: Int,
    val rubricScore: Int,
    val category: String,
    val rationale: String,
    val nextAction: String,
    val criteria: List<RubricCriterionScore>
)

data class SortedScoredItem(
    val itemId: String,
    val title: String,
    val itemType: String,
    val assignedCategory: String,
    val priorityTier: String,
    val scorePercent: Int,
    val reason: String
)

data class BatchSortScoreResult(
    val headline: String,
    val items: List<SortedScoredItem>
)

data class ExtractedDocMetric(
    val label: String,
    val value: String
)

data class DocumentAnalysisResult(
    val fileName: String,
    val formatLabel: String,
    val documentType: String,
    val summary: String,
    val keyPoints: List<String>,
    val structuredData: List<ExtractedDocMetric>,
    val suggestedAction: String
)

data class SmartMatchHit(
    val itemId: String,
    val itemKind: String,
    val title: String,
    val subtitle: String,
    val similarityPercent: Int,
    val matchReason: String,
    val tabIndex: Int
)

data class SmartSearchResult(
    val querySummary: String,
    val matches: List<SmartMatchHit>
)

class StrideAiRepository {

    private fun buildSystemInstruction(liveContext: String): Content = content {
        text(
            """
            You are Stride Intelligence, an analytical, encouraging personal finance and life-OS advisor inside the STRIDE 2027 Android app.
            Be concise, actionable, and ground every recommendation in the user's real live numbers below.
            Never invent fake balances or transactions. If the user has not logged data yet, invite them to add their first account, goal, or habit.

            LIVE USER SNAPSHOT:
            $liveContext
            """.trimIndent()
        )
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemContext: String,
        enableSearch: Boolean = false
    ): GenerativeModel {
        val toolsList = if (enableSearch) listOf(Tool.googleSearch()) else emptyList()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = toolsList.ifEmpty { null },
            systemInstruction = buildSystemInstruction(systemContext)
        )
    }

    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "merchant" to Schema.string(description = "Merchant, vendor, or transaction title"),
            "amountMajor" to Schema.double(description = "Total amount in major currency units"),
            "category" to Schema.enumeration(
                values = listOf("Food", "Transport", "Utilities", "Shopping", "Entertainment", "Rent", "Salary", "General"),
                description = "Best matching budget category"
            ),
            "txType" to Schema.enumeration(
                values = listOf("expense", "income", "savings"),
                description = "Transaction type"
            ),
            "summary" to Schema.string(description = "Brief 1-sentence note on the receipt or document")
        )
    )

    private val primaryReceiptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackReceiptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = receiptSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val primaryMediaAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackMediaAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val habitCoachingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short punchy 5-9 word coaching headline"),
            "focusHabit" to Schema.string(description = "Name of the single highest-leverage habit or routine to prioritize"),
            "consistencyDiagnosis" to Schema.string(description = "1-2 sentences diagnosing weekly consistency trends and friction patterns"),
            "recommendations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short actionable recommendation title"),
                        "detail" to Schema.string(description = "Concrete 1-2 sentence behavioral execution tip"),
                        "impactTag" to Schema.string(description = "Short tag like Streak Shield, Routine Stack, or Weekend Boost")
                    )
                ),
                description = "2 to 3 specific, practical habit coaching actions"
            ),
            "encouragement" to Schema.string(description = "Brief encouraging closing line anchored in 2027 momentum")
        )
    )

    private val primaryHabitCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = habitCoachingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackHabitCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = habitCoachingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "verdict" to Schema.enumeration(
                values = listOf("YES", "NO", "WAIT"),
                description = "Calibrated decision verdict"
            ),
            "confidencePercent" to Schema.integer(description = "Confidence from 0 to 100"),
            "rubricScore" to Schema.integer(description = "Calibrated rubric score from 0 to 100"),
            "category" to Schema.string(description = "Short classification tag like Impulse Check, High-ROI Goal, or Budget Safe"),
            "rationale" to Schema.string(description = "1-2 sentence rationale grounded in the user's real live numbers"),
            "nextAction" to Schema.string(description = "Specific concrete next step"),
            "criteria" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "criterion" to Schema.string(description = "Rubric criterion name"),
                        "scoreOutOf10" to Schema.integer(description = "Score from 1 to 10"),
                        "note" to Schema.string(description = "Short 1-line note")
                    )
                ),
                description = "3 to 4 calibrated rubric criteria"
            )
        )
    )

    private val primaryDecisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fallbackDecisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = decisionSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val batchSortSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "Short summary headline of the sorted prioritization"),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "itemId" to Schema.string(description = "Exact ID of the item from input"),
                        "title" to Schema.string(description = "Item title"),
                        "itemType" to Schema.string(description = "Goal, Habit, Budget, or Transaction"),
                        "assignedCategory" to Schema.string(description = "Assigned category or theme"),
                        "priorityTier" to Schema.enumeration(
                            values = listOf("P1 Critical", "P2 High", "P3 Steady", "P4 Defer"),
                            description = "Calibrated priority tier"
                        ),
                        "scorePercent" to Schema.integer(description = "0 to 100 calibrated rubric impact/fit score"),
                        "reason" to Schema.string(description = "Concise 1-sentence reason for this score and category")
                    )
                ),
                description = "Sorted items ordered highest score first"
            )
        )
    )

    private val primaryBatchSortModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = batchSortSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val fallbackBatchSortModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = batchSortSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val documentAnalysisSchema = Schema.obj(
        properties = mapOf(
            "documentType" to Schema.string(description = "Classified document type e.g. Bank Statement, Invoice, Budget Sheet, Pitch Deck, Contract"),
            "summary" to Schema.string(description = "Clear 2-3 sentence executive summary grounded in the uploaded file"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 key takeaways extracted directly from the file"
            ),
            "structuredData" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Metric, line item, date, entity, or field name"),
                        "value" to Schema.string(description = "Extracted value, amount, or status")
                    )
                ),
                description = "4 to 10 key structured data fields or figures found in the file"
            ),
            "suggestedAction" to Schema.string(description = "1 practical action inside Stride OS based on this file")
        )
    )

    private val primaryDocAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = documentAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackDocAnalysisModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = documentAnalysisSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val smartSearchSchema = Schema.obj(
        properties = mapOf(
            "querySummary" to Schema.string(description = "Brief 1-sentence interpretation of what the user is searching or matching for"),
            "matches" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "itemId" to Schema.string(description = "Exact ID from the Stride index"),
                        "itemKind" to Schema.enumeration(
                            values = listOf("Goal", "Transaction", "Habit", "Budget", "Account", "Asset"),
                            description = "Entity kind"
                        ),
                        "title" to Schema.string(description = "Title of the matched item"),
                        "subtitle" to Schema.string(description = "Amount, streak, category, or status summary"),
                        "similarityPercent" to Schema.integer(description = "Semantic similarity score 0 to 100"),
                        "matchReason" to Schema.string(description = "Short explanation of why this semantically matches the query/media"),
                        "tabIndex" to Schema.integer(description = "0=Home, 1=Goals, 2=Money, 3=Habits")
                    )
                ),
                description = "Top semantic matches ordered from highest similarityPercent to lowest"
            )
        )
    )

    private val primarySmartSearchTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartSearchSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val primarySmartSearchMultimodalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartSearchSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackSmartSearchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = smartSearchSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val ttsModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.1-flash-tts-preview",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    suspend fun streamAdvisorChat(
        userMessage: String,
        historyPairs: List<Pair<String, String>>,
        liveContext: String,
        deepThinking: Boolean,
        enableSearch: Boolean,
        attachedBitmap: Bitmap? = null,
        attachedBytes: ByteArray? = null,
        attachedMimeType: String? = null,
        attachedExtractedDocText: String? = null,
        attachedFileName: String? = null,
        onChunk: (String) -> Unit
    ): Result<String> {
        return try {
            val historyContents = historyPairs.takeLast(12).map { (role, text) ->
                content(role = if (role == "user") "user" else "model") {
                    text(text)
                }
            }

            val primary = createTextModel(
                modelName = "gemini-4-hydrogen",
                level = if (deepThinking) ThinkingLevel.HIGH else ThinkingLevel.LOW,
                systemContext = liveContext,
                enableSearch = enableSearch
            )
            val fallback = createTextModel(
                modelName = "gemini-3.5-flash-lite",
                level = ThinkingLevel.MINIMAL,
                systemContext = liveContext,
                enableSearch = false
            )

            val userTurnContent = content("user") {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                if (attachedBytes != null && !attachedMimeType.isNullOrBlank()) {
                    inlineData(attachedBytes, attachedMimeType)
                }
                if (!attachedExtractedDocText.isNullOrBlank()) {
                    val label = attachedFileName ?: "Uploaded Document"
                    text("UPLOADED FILE ($label) EXTRACTED CONTENT:\n$attachedExtractedDocText\n\nUSER QUESTION:\n$userMessage")
                } else {
                    text(userMessage)
                }
            }

            val hasMedia = attachedBitmap != null || attachedBytes != null || !attachedExtractedDocText.isNullOrBlank()
            val primaryBudget = if (deepThinking || hasMedia) 45_000L else PRIMARY_TIMEOUT_MS
            val fullText = runWithFallback(
                primary = primary,
                fallback = fallback,
                primaryTimeoutMs = primaryBudget,
                fallbackTimeoutMs = FALLBACK_TIMEOUT_MS
            ) { model ->
                val chat = model.startChat(history = historyContents)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userTurnContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }

            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Model returned an empty response."))
            } else {
                Result.success(fullText)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Advisor chat timed out", e)
            Result.failure(IllegalStateException("Request timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Advisor chat failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeReceiptImage(
        bitmap: Bitmap,
        displayCurrencyCode: String
    ): Result<ParsedReceiptData> {
        return try {
            val prompt = content {
                image(bitmap)
                text(
                    "Analyze this receipt, invoice, M-PESA message screenshot, or financial document. " +
                        "Extract the merchant/title, total amount in $displayCurrencyCode (or the printed numeric value), " +
                        "best matching category, transaction type (expense/income/savings), and a 1-sentence summary."
                )
            }
            val jsonString = runWithFallback(primaryReceiptModel, fallbackReceiptModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty receipt JSON."))
            }
            val obj = JSONObject(jsonString)
            Result.success(
                ParsedReceiptData(
                    merchant = obj.optString("merchant", "Scanned Receipt").ifBlank { "Scanned Receipt" },
                    amountMajor = obj.optDouble("amountMajor", 0.0).coerceAtLeast(0.0),
                    category = obj.optString("category", "General"),
                    txType = obj.optString("txType", "expense"),
                    summary = obj.optString("summary", "Receipt parsed by Gemini.")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Receipt analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateHabitCoaching(
        habitAnalyticsContext: String,
        liveUserContext: String
    ): Result<HabitCoachRecommendation> {
        return try {
            val prompt = """
                You are Stride Intelligence's behavioral habit coach.
                Analyze the user's real habit completion heatmap, streak history, weekly consistency scores, and routine breakdown below.
                Return specific, concrete coaching grounded in their actual numbers (or if they have no habits yet, help them design their keystone 2027 habit stack).

                $habitAnalyticsContext

                OVERALL LIFE SNAPSHOT:
                $liveUserContext
            """.trimIndent()

            val jsonString = runWithFallback(primaryHabitCoachModel, fallbackHabitCoachModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty coaching response."))
            }
            val obj = JSONObject(jsonString)
            val recArray = obj.optJSONArray("recommendations")
            val actions = if (recArray != null) {
                (0 until recArray.length()).mapNotNull { idx ->
                    val item = recArray.optJSONObject(idx) ?: return@mapNotNull null
                    val title = item.optString("title").trim()
                    val detail = item.optString("detail").trim()
                    if (title.isBlank() || detail.isBlank()) null
                    else HabitCoachAction(
                        title = title,
                        detail = detail,
                        impactTag = item.optString("impactTag", "Momentum").ifBlank { "Momentum" }
                    )
                }
            } else emptyList()

            Result.success(
                HabitCoachRecommendation(
                    headline = obj.optString("headline", "Habit Momentum Coaching").ifBlank { "Habit Momentum Coaching" },
                    focusHabit = obj.optString("focusHabit", "Daily Consistency").ifBlank { "Daily Consistency" },
                    consistencyDiagnosis = obj.optString("consistencyDiagnosis", "").ifBlank {
                        "Review your routine cadence to protect your active streak."
                    },
                    recommendations = actions,
                    encouragement = obj.optString("encouragement", "Every completed check-in compounds into your 2027 goals.")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Habit coaching timed out", e)
            Result.failure(IllegalStateException("Habit coaching timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Habit coaching failed", e)
            Result.failure(e)
        }
    }

    suspend fun evaluateDecisionAndScore(
        question: String,
        liveContext: String
    ): Result<DecisionScoreResult> {
        return try {
            val prompt = """
                You are Stride's calibrated decision & rubric scoring engine.
                Evaluate this user decision, purchase check, or prioritization question against their real financial capacity, budgets, goals, and habits.
                Return a calibrated verdict (YES, NO, or WAIT), confidencePercent (0-100), rubricScore (0-100), category tag, concise rationale, concrete nextAction, and 3-4 rubric criteria (scoreOutOf10).

                DECISION / QUESTION:
                $question

                LIVE USER SNAPSHOT:
                $liveContext
            """.trimIndent()

            val jsonString = runWithFallback(primaryDecisionModel, fallbackDecisionModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty decision score."))
            }
            val obj = JSONObject(jsonString)
            val criteriaArr = obj.optJSONArray("criteria")
            val criteria = if (criteriaArr != null) {
                (0 until criteriaArr.length()).mapNotNull { idx ->
                    val item = criteriaArr.optJSONObject(idx) ?: return@mapNotNull null
                    val name = item.optString("criterion").trim()
                    if (name.isBlank()) null
                    else RubricCriterionScore(
                        criterion = name,
                        scoreOutOf10 = item.optInt("scoreOutOf10", 5).coerceIn(1, 10),
                        note = item.optString("note", "").trim()
                    )
                }
            } else emptyList()

            Result.success(
                DecisionScoreResult(
                    question = question,
                    verdict = obj.optString("verdict", "WAIT").uppercase().let {
                        if (it in listOf("YES", "NO", "WAIT")) it else "WAIT"
                    },
                    confidencePercent = obj.optInt("confidencePercent", 75).coerceIn(0, 100),
                    rubricScore = obj.optInt("rubricScore", 70).coerceIn(0, 100),
                    category = obj.optString("category", "Financial Check").ifBlank { "Financial Check" },
                    rationale = obj.optString("rationale", "Reviewed against your current cashflow and goals."),
                    nextAction = obj.optString("nextAction", "Review your monthly budget surplus before committing."),
                    criteria = criteria
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Decision scoring timed out", e)
            Result.failure(IllegalStateException("Decision evaluation timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Decision scoring failed", e)
            Result.failure(e)
        }
    }

    suspend fun sortAndScoreItems(
        focusArea: String,
        itemsContext: String,
        liveContext: String
    ): Result<BatchSortScoreResult> {
        return try {
            val prompt = """
                You are Stride's calibrated triage, sorting, categorization, and rubric scoring engine.
                Sort and score the items below for focusArea="$focusArea" from highest impact/urgency to lowest.
                For each item, preserve its exact itemId and title, assign a clean category, a priorityTier (P1 Critical, P2 High, P3 Steady, P4 Defer), a scorePercent (0-100), and a concise reason.

                ITEMS TO SORT & SCORE:
                $itemsContext

                LIVE USER SNAPSHOT:
                $liveContext
            """.trimIndent()

            val jsonString = runWithFallback(primaryBatchSortModel, fallbackBatchSortModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty sort/score list."))
            }
            val obj = JSONObject(jsonString)
            val arr = obj.optJSONArray("items")
            val parsed = if (arr != null) {
                (0 until arr.length()).mapNotNull { idx ->
                    val item = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val title = item.optString("title").trim()
                    if (title.isBlank()) null
                    else SortedScoredItem(
                        itemId = item.optString("itemId", "item_$idx"),
                        title = title,
                        itemType = item.optString("itemType", focusArea),
                        assignedCategory = item.optString("assignedCategory", "General"),
                        priorityTier = item.optString("priorityTier", "P2 High"),
                        scorePercent = item.optInt("scorePercent", 65).coerceIn(0, 100),
                        reason = item.optString("reason", "")
                    )
                }.sortedByDescending { it.scorePercent }
            } else emptyList()

            Result.success(
                BatchSortScoreResult(
                    headline = obj.optString("headline", "Prioritized $focusArea Ranking").ifBlank { "Prioritized Ranking" },
                    items = parsed
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Batch sort/score timed out", e)
            Result.failure(IllegalStateException("Sorting timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Batch sort/score failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeDocumentStructured(
        payload: PreparedDocumentPayload,
        userQuestion: String?,
        liveContext: String
    ): Result<DocumentAnalysisResult> {
        return try {
            val promptInstruction = buildString {
                appendLine("You are Stride Document Intelligence powered by Gemini 4 Hydrogen.")
                appendLine("Analyze the uploaded ${payload.formatLabel} file named '${payload.fileName}'.")
                appendLine("Summarize key points, extract structured data (amounts, dates, entities, KPIs, or action items), and answer the user's question strictly grounded in the file.")
                if (!userQuestion.isNullOrBlank()) {
                    appendLine("USER FOCUS QUESTION: $userQuestion")
                }
                appendLine("\nUSER STRIDE CONTEXT:\n$liveContext")
            }

            val promptContent = content {
                if (payload.inlineBytes != null && !payload.inlineMimeType.isNullOrBlank()) {
                    inlineData(payload.inlineBytes, payload.inlineMimeType)
                }
                if (!payload.extractedText.isNullOrBlank()) {
                    text("FILE CONTENT (${payload.fileName} · ${payload.formatLabel}):\n${payload.extractedText}\n\n")
                }
                text(promptInstruction)
            }

            val jsonString = runWithFallback(
                primary = primaryDocAnalysisModel,
                fallback = fallbackDocAnalysisModel,
                primaryTimeoutMs = 40_000L,
                fallbackTimeoutMs = 35_000L
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty document analysis."))
            }
            val obj = JSONObject(jsonString)
            val keyPointsArr = obj.optJSONArray("keyPoints")
            val keyPoints = if (keyPointsArr != null) {
                (0 until keyPointsArr.length()).mapNotNull { idx ->
                    keyPointsArr.optString(idx).trim().takeIf { it.isNotEmpty() }
                }
            } else emptyList()

            val dataArr = obj.optJSONArray("structuredData")
            val structured = if (dataArr != null) {
                (0 until dataArr.length()).mapNotNull { idx ->
                    val item = dataArr.optJSONObject(idx) ?: return@mapNotNull null
                    val label = item.optString("label").trim()
                    val value = item.optString("value").trim()
                    if (label.isBlank() || value.isBlank()) null
                    else ExtractedDocMetric(label = label, value = value)
                }
            } else emptyList()

            Result.success(
                DocumentAnalysisResult(
                    fileName = payload.fileName,
                    formatLabel = payload.formatLabel,
                    documentType = obj.optString("documentType", "${payload.formatLabel} Document"),
                    summary = obj.optString("summary", "Document analyzed successfully."),
                    keyPoints = keyPoints,
                    structuredData = structured,
                    suggestedAction = obj.optString("suggestedAction", "Ask follow-up questions in Stride AI chat.")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Document analysis timed out", e)
            Result.failure(IllegalStateException("Document analysis timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Document analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun smartSearchAndMatch(
        query: String,
        attachedBitmap: Bitmap?,
        attachedAudioWav: ByteArray?,
        indexContext: String
    ): Result<SmartSearchResult> {
        return try {
            val isMultimodal = attachedBitmap != null || attachedAudioWav != null
            val primary = if (isMultimodal) primarySmartSearchMultimodalModel else primarySmartSearchTextModel
            val promptContent = content {
                if (attachedBitmap != null) {
                    image(attachedBitmap)
                }
                if (attachedAudioWav != null) {
                    inlineData(attachedAudioWav, "audio/wav")
                }
                text(
                    """
                    You are Stride Smart Search & Match — a semantic and multimodal similarity matching engine.
                    Given the user's query (and any attached image or voice audio), rank the most semantically related items from the user's Stride OS Index below.
                    Understand synonyms, intent, and financial/life connections (e.g. "morning coffee" matches Java House transactions or Morning Routine habits; a photo of a laptop or textbook matches Electronics/Education goals).
                    Assign a calibrated similarityPercent (0 to 100) and a brief matchReason. Return up to 8 strongest matches with similarityPercent >= 30.

                    SEARCH QUERY: ${query.ifBlank { "Match this attached image or audio to my Stride goals, habits, budgets, or transactions." }}

                    STRIDE OS INDEX:
                    $indexContext
                    """.trimIndent()
                )
            }

            val jsonString = runWithFallback(
                primary = primary,
                fallback = fallbackSmartSearchModel,
                primaryTimeoutMs = if (isMultimodal) 30_000L else 20_000L,
                fallbackTimeoutMs = 30_000L
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Model returned empty search matches."))
            }
            val obj = JSONObject(jsonString)
            val arr = obj.optJSONArray("matches")
            val hits = if (arr != null) {
                (0 until arr.length()).mapNotNull { idx ->
                    val item = arr.optJSONObject(idx) ?: return@mapNotNull null
                    val title = item.optString("title").trim()
                    if (title.isBlank()) null
                    else SmartMatchHit(
                        itemId = item.optString("itemId", "match_$idx"),
                        itemKind = item.optString("itemKind", "Goal"),
                        title = title,
                        subtitle = item.optString("subtitle", ""),
                        similarityPercent = item.optInt("similarityPercent", 60).coerceIn(0, 100),
                        matchReason = item.optString("matchReason", ""),
                        tabIndex = item.optInt("tabIndex", 0).coerceIn(0, 4)
                    )
                }.sortedByDescending { it.similarityPercent }
            } else emptyList()

            Result.success(
                SmartSearchResult(
                    querySummary = obj.optString("querySummary", "Semantic matches for your Stride OS"),
                    matches = hits
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart search timed out", e)
            Result.failure(IllegalStateException("Smart match timed out. Please try again."))
        } catch (e: Exception) {
            Log.e(TAG, "Smart search failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeVideoOrMedia(
        mediaBytes: ByteArray,
        mimeType: String,
        promptText: String
    ): Result<String> {
        return try {
            val prompt = content {
                inlineData(mediaBytes, mimeType)
                text(promptText)
            }
            val resultText = runWithFallback(
                primary = primaryMediaAnalysisModel,
                fallback = fallbackMediaAnalysisModel,
                primaryTimeoutMs = 35_000L,
                fallbackTimeoutMs = 25_000L
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }
            if (resultText.isBlank()) {
                Result.failure(IllegalStateException("No analysis returned."))
            } else {
                Result.success(resultText)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Media analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun transcribeAndRespondAudio(
        wavBytes: ByteArray,
        liveContext: String
    ): Result<Pair<String, String>> {
        return try {
            val prompt = content {
                inlineData(wavBytes, "audio/wav")
                text(
                    "Transcribe the spoken audio accurately, then provide a helpful concise response grounded in this user's live Stride OS snapshot:\n$liveContext\n" +
                        "Format strictly as:\nTRANSCRIPT: <what the user said>\nRESPONSE: <your concise answer>"
                )
            }
            val raw = runWithFallback(primaryMediaAnalysisModel, fallbackMediaAnalysisModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val transcript = raw.substringAfter("TRANSCRIPT:", "").substringBefore("RESPONSE:").trim()
                .ifBlank { "Voice query" }
            val reply = raw.substringAfter("RESPONSE:", raw).trim().ifBlank { raw }
            Result.success(transcript to reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio transcription failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSpeechBriefing(briefingText: String): Result<TtsAudioResult> {
        return try {
            val response = withTimeout(30_000L) {
                ttsModel.generateContent("Read this personal briefing warmly and clearly:\n$briefingText")
            }
            val inlinePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
            if (inlinePart != null) {
                Result.success(TtsAudioResult(inlinePart.inlineData, inlinePart.mimeType))
            } else {
                Result.failure(IllegalStateException("No audio stream returned by TTS model."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "TTS generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateVisionBoardImage(
        promptText: String,
        aspectRatio: AspectRatio,
        imageSize: ImageSize,
        inputBitmap: Bitmap? = null
    ): Result<Bitmap> {
        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio)
                    .setImageSize(imageSize)
                    .build()
            }
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-nano-banana-2.1",
                generationConfig = config
            )
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                if (inputBitmap != null) {
                    model.generateContent(
                        content {
                            image(inputBitmap)
                            text(promptText)
                        }
                    )
                } else {
                    model.generateContent(promptText)
                }
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()?.image
            if (bitmap != null) {
                Result.success(bitmap)
            } else {
                Result.failure(IllegalStateException("No image was returned by the model."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun playPcmOrWavAudio(audioBytes: ByteArray, mimeType: String) = withContext(Dispatchers.IO) {
        val isWav = mimeType.contains("wav", ignoreCase = true) ||
            (audioBytes.size > 44 && audioBytes[0] == 'R'.code.toByte() && audioBytes[1] == 'I'.code.toByte())
        val pcmBytes = if (isWav && audioBytes.size > 44) audioBytes.copyOfRange(44, audioBytes.size) else audioBytes
        val sampleRate = if (isWav && audioBytes.size > 28) {
            ((audioBytes[24].toInt() and 0xFF)) or
                ((audioBytes[25].toInt() and 0xFF) shl 8) or
                ((audioBytes[26].toInt() and 0xFF) shl 16) or
                ((audioBytes[27].toInt() and 0xFF) shl 24)
        } else {
            24000
        }.coerceIn(8000, 48000)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcmBytes.size.coerceAtMost(65536))

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        try {
            val staticTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcmBytes.size.coerceAtLeast(minBuf))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track.release()
            staticTrack.play()
            staticTrack.write(pcmBytes, 0, pcmBytes.size)
            staticTrack.stop()
            staticTrack.release()
        } catch (e: Exception) {
            Log.e(TAG, "Audio playback failed", e)
            runCatching { track.release() }
        }
    }
}
