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
                text(userMessage)
            }

            val hasMedia = attachedBitmap != null || attachedBytes != null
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
