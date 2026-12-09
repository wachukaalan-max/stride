package com.example.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioRecorderHelper
import com.example.data.BatchSortScoreResult
import com.example.data.DecisionScoreResult
import com.example.data.DocumentAnalysisResult
import com.example.data.DocumentTextExtractor
import com.example.data.HabitCoachRecommendation
import com.example.data.ParsedReceiptData
import com.example.data.PreparedDocumentPayload
import com.example.data.SmartSearchResult
import com.example.data.StrideAiRepository
import com.example.data.StrideDataRepository
import com.example.model.AiMessageRecord
import com.example.model.HabitAnalyticsSummary
import com.example.model.StrideAlert
import com.example.model.UiState
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface ChatToolItem {
    val id: String
    val createdAtMs: Long

    data class ImageResult(
        override val id: String,
        override val createdAtMs: Long,
        val prompt: String,
        val isEdit: Boolean,
        val state: UiState<Bitmap>
    ) : ChatToolItem

    data class ReceiptResult(
        override val id: String,
        override val createdAtMs: Long,
        val state: UiState<ParsedReceiptData>
    ) : ChatToolItem

    data class VideoResult(
        override val id: String,
        override val createdAtMs: Long,
        val prompt: String,
        val state: UiState<String>
    ) : ChatToolItem

    data class SignalsSummary(
        override val id: String,
        override val createdAtMs: Long,
        val alerts: List<StrideAlert>
    ) : ChatToolItem

    data class DecisionResult(
        override val id: String,
        override val createdAtMs: Long,
        val question: String,
        val state: UiState<DecisionScoreResult>
    ) : ChatToolItem

    data class SortScoreResult(
        override val id: String,
        override val createdAtMs: Long,
        val focusArea: String,
        val state: UiState<BatchSortScoreResult>
    ) : ChatToolItem

    data class DocumentResult(
        override val id: String,
        override val createdAtMs: Long,
        val fileName: String,
        val formatLabel: String,
        val state: UiState<DocumentAnalysisResult>
    ) : ChatToolItem

    data class SmartMatchResult(
        override val id: String,
        override val createdAtMs: Long,
        val queryLabel: String,
        val state: UiState<SmartSearchResult>
    ) : ChatToolItem
}

sealed interface ChatPendingAttachment {
    val id: String
    val label: String

    data class Image(
        override val id: String,
        override val label: String,
        val bitmap: Bitmap
    ) : ChatPendingAttachment

    data class Document(
        override val id: String,
        override val label: String,
        val payload: PreparedDocumentPayload
    ) : ChatPendingAttachment
}

class StrideAiViewModel(
    private val aiRepo: StrideAiRepository,
    private val firestoreRepo: StrideDataRepository
) : ViewModel() {

    private val audioRecorder = AudioRecorderHelper()
    private var recordingJob: Job? = null

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _deepThinkingEnabled = MutableStateFlow(false)
    val deepThinkingEnabled: StateFlow<Boolean> = _deepThinkingEnabled.asStateFlow()

    private val _searchGroundingEnabled = MutableStateFlow(false)
    val searchGroundingEnabled: StateFlow<Boolean> = _searchGroundingEnabled.asStateFlow()

    private val _receiptState = MutableStateFlow<UiState<ParsedReceiptData>?>(null)
    val receiptState: StateFlow<UiState<ParsedReceiptData>?> = _receiptState.asStateFlow()

    private val _mediaAnalysisState = MutableStateFlow<UiState<String>?>(null)
    val mediaAnalysisState: StateFlow<UiState<String>?> = _mediaAnalysisState.asStateFlow()

    private val _isRecordingVoice = MutableStateFlow(false)
    val isRecordingVoice: StateFlow<Boolean> = _isRecordingVoice.asStateFlow()

    private val _voiceTranscript = MutableStateFlow<String?>(null)
    val voiceTranscript: StateFlow<String?> = _voiceTranscript.asStateFlow()

    private val _isSpeakingTts = MutableStateFlow(false)
    val isSpeakingTts: StateFlow<Boolean> = _isSpeakingTts.asStateFlow()

    private val _ttsError = MutableStateFlow<String?>(null)
    val ttsError: StateFlow<String?> = _ttsError.asStateFlow()

    private val _imageStudioState = MutableStateFlow<UiState<Bitmap>?>(null)
    val imageStudioState: StateFlow<UiState<Bitmap>?> = _imageStudioState.asStateFlow()

    private val _toolTimeline = MutableStateFlow<List<ChatToolItem>>(emptyList())
    val toolTimeline: StateFlow<List<ChatToolItem>> = _toolTimeline.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<ChatPendingAttachment?>(null)
    val pendingAttachment: StateFlow<ChatPendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _habitCoachingState = MutableStateFlow<UiState<HabitCoachRecommendation>?>(null)
    val habitCoachingState: StateFlow<UiState<HabitCoachRecommendation>?> = _habitCoachingState.asStateFlow()

    private val _smartSearchState = MutableStateFlow<UiState<SmartSearchResult>?>(null)
    val smartSearchState: StateFlow<UiState<SmartSearchResult>?> = _smartSearchState.asStateFlow()

    private val _activeDocumentPayload = MutableStateFlow<PreparedDocumentPayload?>(null)
    val activeDocumentPayload: StateFlow<PreparedDocumentPayload?> = _activeDocumentPayload.asStateFlow()

    fun attachImage(bitmap: Bitmap, label: String) {
        _chatError.value = null
        _pendingAttachment.value = ChatPendingAttachment.Image(
            id = "att_${UUID.randomUUID()}",
            label = label,
            bitmap = bitmap
        )
    }

    fun attachDocument(bytes: ByteArray, mimeType: String, fileName: String) {
        if (bytes.isEmpty()) {
            _chatError.value = "Selected file is empty."
            return
        }
        if (bytes.size > 18 * 1024 * 1024) {
            _chatError.value = "File exceeds Gemini's 18 MB inline attachment limit."
            return
        }
        _chatError.value = null
        val prepared = DocumentTextExtractor.prepare(bytes, mimeType, fileName)
        _activeDocumentPayload.value = prepared
        _pendingAttachment.value = ChatPendingAttachment.Document(
            id = "att_${UUID.randomUUID()}",
            label = "${prepared.fileName} (${prepared.formatLabel})",
            payload = prepared
        )
    }

    fun clearPendingAttachment() {
        _pendingAttachment.value = null
    }

    fun clearActiveDocumentContext() {
        _activeDocumentPayload.value = null
    }

    fun clearSmartSearchState() {
        _smartSearchState.value = null
    }

    fun toggleDeepThinking() {
        _deepThinkingEnabled.value = !_deepThinkingEnabled.value
    }

    fun setDeepThinking(enabled: Boolean) {
        _deepThinkingEnabled.value = enabled
    }

    fun toggleSearchGrounding() {
        _searchGroundingEnabled.value = !_searchGroundingEnabled.value
    }

    fun setSearchGrounding(enabled: Boolean) {
        _searchGroundingEnabled.value = enabled
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun clearReceiptState() {
        _receiptState.value = null
    }

    fun clearMediaAnalysisState() {
        _mediaAnalysisState.value = null
    }

    fun removeToolItem(id: String) {
        _toolTimeline.update { list -> list.filterNot { it.id == id } }
    }

    fun sendAdvisorMessage(
        prompt: String,
        existingMessages: List<AiMessageRecord>,
        liveContext: String,
        overrideDeepThinking: Boolean? = null,
        overrideSearch: Boolean? = null
    ) {
        val attachment = _pendingAttachment.value
        val rawPrompt = prompt.trim()
        val effectivePrompt = when {
            rawPrompt.isNotEmpty() -> rawPrompt
            attachment is ChatPendingAttachment.Image -> "Analyze this image and tell me how it helps or affects my Stride finances or goals."
            attachment is ChatPendingAttachment.Document -> "Summarize and analyze this attached file (${attachment.label}) for my Stride OS."
            else -> ""
        }
        if (effectivePrompt.isEmpty() || _isChatLoading.value) return

        val useThinking = overrideDeepThinking ?: _deepThinkingEnabled.value
        val useSearch = overrideSearch ?: _searchGroundingEnabled.value
        _pendingAttachment.value = null

        val docAttachment = (attachment as? ChatPendingAttachment.Document)?.payload ?: _activeDocumentPayload.value
        val savedUserText = when (attachment) {
            is ChatPendingAttachment.Image -> "[Photo: ${attachment.label}]\n$effectivePrompt"
            is ChatPendingAttachment.Document -> "[File: ${attachment.label}]\n$effectivePrompt"
            null -> effectivePrompt
        }

        viewModelScope.launch {
            _chatError.value = null
            _isChatLoading.value = true
            _streamingReply.value = ""

            firestoreRepo.saveAiMessage(
                role = "user",
                text = savedUserText,
                usedSearch = useSearch,
                usedDeepThinking = useThinking
            )

            val historyPairs = existingMessages.map { it.role to it.text }
            val result = aiRepo.streamAdvisorChat(
                userMessage = effectivePrompt,
                historyPairs = historyPairs,
                liveContext = liveContext,
                deepThinking = useThinking,
                enableSearch = useSearch,
                attachedBitmap = (attachment as? ChatPendingAttachment.Image)?.bitmap,
                attachedBytes = docAttachment?.inlineBytes,
                attachedMimeType = docAttachment?.inlineMimeType,
                attachedExtractedDocText = docAttachment?.extractedText,
                attachedFileName = docAttachment?.fileName,
                onChunk = { partial ->
                    _streamingReply.value = partial
                }
            )

            _isChatLoading.value = false
            _streamingReply.value = null

            result.onSuccess { reply ->
                firestoreRepo.saveAiMessage(
                    role = "assistant",
                    text = reply,
                    usedSearch = useSearch,
                    usedDeepThinking = useThinking
                )
            }.onFailure { err ->
                _chatError.value = err.localizedMessage ?: "Gemini request failed."
            }
        }
    }

    fun clearChatHistory(messages: List<AiMessageRecord>) {
        _toolTimeline.value = emptyList()
        _pendingAttachment.value = null
        _chatError.value = null
        _voiceTranscript.value = null
        viewModelScope.launch {
            if (messages.isNotEmpty()) {
                firestoreRepo.clearAiHistory(messages.map { it.id })
            }
        }
    }

    fun analyzeReceipt(bitmap: Bitmap, currencyCode: String) {
        viewModelScope.launch {
            _receiptState.value = UiState.Loading
            val res = aiRepo.analyzeReceiptImage(bitmap, currencyCode)
            _receiptState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Receipt scan failed.") }
            )
        }
    }

    fun analyzeReceiptInChat(bitmap: Bitmap, currencyCode: String) {
        val itemId = "receipt_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.ReceiptResult(
                id = itemId,
                createdAtMs = now,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            _receiptState.value = UiState.Loading
            val res = aiRepo.analyzeReceiptImage(bitmap, currencyCode)
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Receipt scan failed.") }
            )
            _receiptState.value = uiRes
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.ReceiptResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun analyzeVideoOrDocument(bytes: ByteArray, mimeType: String, prompt: String) {
        val cleanPrompt = prompt.trim().ifBlank { "Summarize key financial insights or expenses in this clip." }
        val itemId = "video_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.VideoResult(
                id = itemId,
                createdAtMs = now,
                prompt = cleanPrompt,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            _mediaAnalysisState.value = UiState.Loading
            val res = aiRepo.analyzeVideoOrMedia(bytes, mimeType, cleanPrompt)
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Media analysis failed.") }
            )
            _mediaAnalysisState.value = uiRes
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.VideoResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun postSignalsSummaryInChat(alerts: List<StrideAlert>) {
        val item = ChatToolItem.SignalsSummary(
            id = "signals_${UUID.randomUUID()}",
            createdAtMs = System.currentTimeMillis(),
            alerts = alerts
        )
        _toolTimeline.update { it + item }
    }

    fun startVoiceCapture() {
        if (_isRecordingVoice.value) return
        _voiceTranscript.value = null
        _chatError.value = null
        _isRecordingVoice.value = true
        recordingJob = viewModelScope.launch {
            try {
                audioRecorder.startRecording()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isRecordingVoice.value = false
                _chatError.value = e.localizedMessage ?: "Microphone capture failed."
            }
        }
    }

    fun stopVoiceCaptureAndSend(
        existingMessages: List<AiMessageRecord>,
        liveContext: String
    ) {
        if (!_isRecordingVoice.value) return
        val wavBytes = audioRecorder.stopAndBuildWav()
        recordingJob?.cancel()
        _isRecordingVoice.value = false

        if (wavBytes.size <= 100) {
            _chatError.value = "No audio recorded. Hold or tap mic and speak clearly."
            return
        }

        viewModelScope.launch {
            _isChatLoading.value = true
            _streamingReply.value = "Transcribing voice..."
            val res = aiRepo.transcribeAndRespondAudio(wavBytes, liveContext)
            _isChatLoading.value = false
            _streamingReply.value = null

            res.onSuccess { (transcript, reply) ->
                _voiceTranscript.value = transcript
                firestoreRepo.saveAiMessage(
                    role = "user",
                    text = transcript,
                    usedSearch = false,
                    usedDeepThinking = false
                )
                firestoreRepo.saveAiMessage(
                    role = "assistant",
                    text = reply,
                    usedSearch = false,
                    usedDeepThinking = false
                )
            }.onFailure { err ->
                _chatError.value = err.localizedMessage ?: "Voice transcription failed."
            }
        }
    }

    fun speakBriefing(text: String) {
        if (_isSpeakingTts.value) return
        viewModelScope.launch {
            _isSpeakingTts.value = true
            _ttsError.value = null
            val res = aiRepo.generateSpeechBriefing(text)
            res.onSuccess { audio ->
                aiRepo.playPcmOrWavAudio(audio.audioBytes, audio.mimeType)
            }.onFailure { err ->
                _ttsError.value = err.localizedMessage ?: "Audio briefing failed."
            }
            _isSpeakingTts.value = false
        }
    }

    fun generateVisionBoardImage(
        prompt: String,
        aspectRatio: AspectRatio,
        imageSize: ImageSize,
        editSourceBitmap: Bitmap? = null
    ) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        val itemId = "image_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.ImageResult(
                id = itemId,
                createdAtMs = now,
                prompt = cleanPrompt,
                isEdit = editSourceBitmap != null,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            _imageStudioState.value = UiState.Loading
            val res = aiRepo.generateVisionBoardImage(
                promptText = cleanPrompt,
                aspectRatio = aspectRatio,
                imageSize = imageSize,
                inputBitmap = editSourceBitmap
            )
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Image generation failed.") }
            )
            _imageStudioState.value = uiRes
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.ImageResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun generateHabitCoaching(
        data: StrideDashboardData,
        analytics: HabitAnalyticsSummary
    ) {
        if (_habitCoachingState.value is UiState.Loading) return
        viewModelScope.launch {
            _habitCoachingState.value = UiState.Loading
            val res = aiRepo.generateHabitCoaching(
                habitAnalyticsContext = analytics.toAiContextString(data.habits),
                liveUserContext = data.buildLiveAiContext()
            )
            _habitCoachingState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Failed to generate habit coaching.") }
            )
        }
    }

    fun evaluateDecisionInChat(
        question: String,
        data: StrideDashboardData
    ) {
        val clean = question.trim()
        if (clean.isEmpty()) return
        val itemId = "decide_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.DecisionResult(
                id = itemId,
                createdAtMs = now,
                question = clean,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            val res = aiRepo.evaluateDecisionAndScore(
                question = clean,
                liveContext = data.buildLiveAiContext()
            )
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Decision evaluation failed.") }
            )
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.DecisionResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun sortAndScoreInChat(
        focusArea: String,
        data: StrideDashboardData
    ) {
        val itemId = "sort_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        val itemsContext = buildSortItemsContext(focusArea, data)
        _toolTimeline.update {
            it + ChatToolItem.SortScoreResult(
                id = itemId,
                createdAtMs = now,
                focusArea = focusArea,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            val res = aiRepo.sortAndScoreItems(
                focusArea = focusArea,
                itemsContext = itemsContext,
                liveContext = data.buildLiveAiContext()
            )
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Sorting and scoring failed.") }
            )
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.SortScoreResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun analyzeDocumentInChat(
        payload: PreparedDocumentPayload,
        question: String?,
        data: StrideDashboardData
    ) {
        _activeDocumentPayload.value = payload
        val itemId = "doc_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.DocumentResult(
                id = itemId,
                createdAtMs = now,
                fileName = payload.fileName,
                formatLabel = payload.formatLabel,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            val res = aiRepo.analyzeDocumentStructured(
                payload = payload,
                userQuestion = question,
                liveContext = data.buildLiveAiContext()
            )
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Document analysis failed.") }
            )
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.DocumentResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun runSmartMatchInChat(
        query: String,
        attachedBitmap: Bitmap?,
        data: StrideDashboardData
    ) {
        val label = when {
            query.isNotBlank() && attachedBitmap != null -> "$query (+ attached photo)"
            query.isNotBlank() -> query
            attachedBitmap != null -> "Visual similarity match from photo"
            else -> "High-synergy items in my Stride OS"
        }
        val itemId = "match_${UUID.randomUUID()}"
        val now = System.currentTimeMillis()
        _toolTimeline.update {
            it + ChatToolItem.SmartMatchResult(
                id = itemId,
                createdAtMs = now,
                queryLabel = label,
                state = UiState.Loading
            )
        }
        viewModelScope.launch {
            val res = aiRepo.smartSearchAndMatch(
                query = query,
                attachedBitmap = attachedBitmap,
                attachedAudioWav = null,
                indexContext = buildSemanticIndex(data)
            )
            val uiRes = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Smart match failed.") }
            )
            _toolTimeline.update { list ->
                list.map { item ->
                    if (item.id == itemId && item is ChatToolItem.SmartMatchResult) {
                        item.copy(state = uiRes)
                    } else item
                }
            }
        }
    }

    fun runSmartSearch(
        query: String,
        attachedBitmap: Bitmap?,
        attachedAudioWav: ByteArray?,
        data: StrideDashboardData
    ) {
        if (_smartSearchState.value is UiState.Loading) return
        viewModelScope.launch {
            _smartSearchState.value = UiState.Loading
            val res = aiRepo.smartSearchAndMatch(
                query = query,
                attachedBitmap = attachedBitmap,
                attachedAudioWav = attachedAudioWav,
                indexContext = buildSemanticIndex(data)
            )
            _smartSearchState.value = res.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Smart search failed.") }
            )
        }
    }

    fun scoreSmsBatchWithAi(
        smsSummary: String,
        data: StrideDashboardData,
        onResult: (Result<BatchSortScoreResult>) -> Unit
    ) {
        viewModelScope.launch {
            val res = aiRepo.sortAndScoreItems(
                focusArea = "SMS Transactions Categorization & Budget Fit",
                itemsContext = smsSummary,
                liveContext = data.buildLiveAiContext()
            )
            onResult(res)
        }
    }

    private fun buildSortItemsContext(focusArea: String, data: StrideDashboardData): String {
        val sb = StringBuilder()
        if (focusArea.contains("Goal", ignoreCase = true) || focusArea.contains("All", ignoreCase = true)) {
            data.goals.forEach { g ->
                sb.appendLine("[Goal id=${g.id}] ${g.title} | cat=${g.category} | priority=${g.priority} | progress=${g.progressPercent}% vs expected=${g.expectedPercent}% | due=${g.deadlineIso}")
            }
        }
        if (focusArea.contains("Habit", ignoreCase = true) || focusArea.contains("All", ignoreCase = true)) {
            data.habits.forEach { h ->
                sb.appendLine("[Habit id=${h.id}] ${h.title} | routine=${h.routine} | streak=${h.streak}d | doneCount=${h.completedDates.size}")
            }
        }
        if (focusArea.contains("Transaction", ignoreCase = true) || focusArea.contains("Spend", ignoreCase = true) || focusArea.contains("All", ignoreCase = true)) {
            data.transactions.take(15).forEach { tx ->
                sb.appendLine("[Transaction id=${tx.id}] ${tx.title} | type=${tx.txType} | cat=${tx.category} | amt=${data.formatMoney(tx.amountCents)} | date=${tx.dateIso}")
            }
        }
        if (sb.isBlank()) {
            sb.appendLine("No existing items yet; suggest 3 starter 2027 priorities to create.")
        }
        return sb.toString()
    }

    private fun buildSemanticIndex(data: StrideDashboardData): String {
        val sb = StringBuilder()
        data.goals.forEach { g ->
            sb.appendLine("Goal|id=${g.id}|tab=1|title=${g.title}|sub=${g.category} · ${g.progressPercent}% (${g.priority})")
        }
        data.transactions.take(30).forEach { tx ->
            sb.appendLine("Transaction|id=${tx.id}|tab=2|title=${tx.title}|sub=${tx.category} · ${tx.txType} · ${data.formatMoney(tx.amountCents)} · ${tx.dateIso}")
        }
        data.habits.forEach { h ->
            sb.appendLine("Habit|id=${h.id}|tab=3|title=${h.title}|sub=${h.routine} · ${h.streak}d streak")
        }
        data.budgets.forEach { b ->
            val spent = data.budgetSpendByCategory[b.category] ?: 0L
            sb.appendLine("Budget|id=${b.id}|tab=2|title=${b.category} Budget|sub=${data.formatMoney(spent)} / ${data.formatMoney(b.limitCents)}")
        }
        data.accounts.forEach { a ->
            sb.appendLine("Account|id=${a.id}|tab=2|title=${a.name}|sub=${a.accountType} · ${data.formatMoney(a.balanceCents)}")
        }
        data.assets.forEach { a ->
            sb.appendLine("Asset|id=${a.id}|tab=2|title=${a.name}|sub=${a.category} · ${data.formatMoney(a.valueCents)}")
        }
        if (sb.isBlank()) {
            sb.appendLine("No items saved yet in Stride OS.")
        }
        return sb.toString()
    }
}
