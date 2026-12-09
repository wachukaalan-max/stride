package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DocumentTextExtractor
import com.example.model.AiMessageRecord
import com.example.model.AlertSeverity
import com.example.model.StrideAlert
import com.example.model.UiState
import com.example.ui.components.AssistantDecisionBubble
import com.example.ui.components.AssistantDocumentBubble
import com.example.ui.components.AssistantSmartMatchBubble
import com.example.ui.components.AssistantSortScoreBubble
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors
import com.example.viewmodel.ChatPendingAttachment
import com.example.viewmodel.ChatToolItem
import com.example.viewmodel.StrideAiViewModel
import com.example.viewmodel.StrideDashboardData
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageSize
import java.io.File

private enum class AiSlashCommand(
    val command: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String
) {
    DECIDE(
        command = "/decide",
        title = "Sort, Score & Decide",
        subtitle = "Calibrated yes/no decision check & rubric scoring",
        icon = Icons.Rounded.Checklist,
        accent = StrideColors.WarningAmber,
        tag = "tool_decide_score"
    ),
    SORT_ITEMS(
        command = "/sort",
        title = "Sort & Score Priorities",
        subtitle = "Auto-categorize & rank your 2027 goals, habits & spend",
        icon = Icons.Rounded.Sort,
        accent = StrideColors.StrideEmerald,
        tag = "tool_sort_priorities"
    ),
    ANALYZE_DOC(
        command = "/docs",
        title = "Analyze Docs & Files",
        subtitle = "Summarize & extract PDF, DOCX, XLSX, or PPTX files",
        icon = Icons.Rounded.Description,
        accent = StrideColors.InflowCyan,
        tag = "tool_analyze_docs"
    ),
    SMART_MATCH(
        command = "/match",
        title = "Smart Search & Match",
        subtitle = "Semantic & photo similarity match across your Stride OS",
        icon = Icons.Rounded.Hub,
        accent = StrideColors.StrideMint,
        tag = "tool_smart_match"
    ),
    DEEP_RESEARCH(
        command = "/deep",
        title = "Deep Research",
        subtitle = "High-thinking Gemini analysis on your 2027 goals & wealth",
        icon = Icons.Rounded.Psychology,
        accent = StrideColors.AccentViolet,
        tag = "toggle_deep_thinking"
    ),
    WEB_SEARCH(
        command = "/search",
        title = "Web Search",
        subtitle = "Ground Gemini replies with live Google Search results",
        icon = Icons.Rounded.Public,
        accent = StrideColors.InflowCyan,
        tag = "toggle_google_search"
    ),
    IMAGE_GEN(
        command = "/image",
        title = "Generate Image",
        subtitle = "Create or edit vision board art with Nano Banana 2",
        icon = Icons.Rounded.Image,
        accent = StrideColors.StrideEmerald,
        tag = "tool_image_studio"
    ),
    SCAN_RECEIPT(
        command = "/receipt",
        title = "Scan Receipt",
        subtitle = "Extract merchant, amount & category straight to ledger",
        icon = Icons.Rounded.DocumentScanner,
        accent = StrideColors.StrideMint,
        tag = "ai_scan_receipt_btn"
    ),
    VOICE_BRIEFING(
        command = "/briefing",
        title = "Audio Briefing",
        subtitle = "Hear your live Net Worth & Life Score spoken aloud",
        icon = Icons.Rounded.VolumeUp,
        accent = StrideColors.StrideEmerald,
        tag = "tool_voice_briefing"
    ),
    LIVE_SIGNALS(
        command = "/signals",
        title = "Live Signals",
        subtitle = "Inspect rules engine budget & pace alerts in chat",
        icon = Icons.Rounded.NotificationsActive,
        accent = StrideColors.WarningAmber,
        tag = "tool_live_signals"
    ),
    WEEKLY_REPORT(
        command = "/weekly",
        title = "Weekly Review",
        subtitle = "Open full 2027 weekly progress & wealth summary",
        icon = Icons.Rounded.Assessment,
        accent = StrideColors.TextPrimary,
        tag = "tool_weekly_review"
    )
}

private enum class AttachOption(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String
) {
    DOCUMENT(
        title = "Analyze Docs & Files (PDF, DOCX, XLSX, PPTX)",
        subtitle = "Summarize key points, extract data & ask grounded questions",
        icon = Icons.Rounded.Description,
        accent = StrideColors.InflowCyan,
        tag = "attach_document_btn"
    ),
    CAMERA(
        title = "Take Photo (Camera)",
        subtitle = "Snap a receipt, bill, or document for Gemini",
        icon = Icons.Rounded.CameraAlt,
        accent = StrideColors.StrideEmerald,
        tag = "attach_camera_btn"
    ),
    IMAGE(
        title = "Attach Image",
        subtitle = "Pick a photo or screenshot to chat or smart-match",
        icon = Icons.Rounded.PhotoLibrary,
        accent = StrideColors.StrideMint,
        tag = "attach_image_btn"
    ),
    VIDEO(
        title = "Attach Video Clip",
        subtitle = "Analyze a video clip directly in Gemini chat",
        icon = Icons.Rounded.VideoFile,
        accent = StrideColors.AccentViolet,
        tag = "ai_analyze_video_btn"
    ),
    RECEIPT_EXTRACT(
        title = "Scan Receipt to Ledger",
        subtitle = "Extract structured merchant & amount to log expense",
        icon = Icons.Rounded.DocumentScanner,
        accent = StrideColors.WarningAmber,
        tag = "ai_scan_receipt_btn"
    )
}

private sealed interface ChatTimelineEntry {
    val sortTimeMs: Long
    val stableKey: String

    data class TextMsg(
        val record: AiMessageRecord,
        override val sortTimeMs: Long,
        override val stableKey: String
    ) : ChatTimelineEntry

    data class ToolMsg(
        val tool: ChatToolItem,
        override val sortTimeMs: Long = tool.createdAtMs,
        override val stableKey: String = tool.id
    ) : ChatTimelineEntry
}

@Composable
fun AiScreen(
    data: StrideDashboardData,
    aiViewModel: StrideAiViewModel,
    onOpenWeeklyReport: () -> Unit,
    onNavigateToTab: (Int) -> Unit = {},
    onApplyParsedReceipt: (merchant: String, amountMajor: Double, category: String, txType: String) -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    val streamingReply by aiViewModel.streamingReply.collectAsStateWithLifecycle()
    val isChatLoading by aiViewModel.isChatLoading.collectAsStateWithLifecycle()
    val chatError by aiViewModel.chatError.collectAsStateWithLifecycle()
    val deepThinking by aiViewModel.deepThinkingEnabled.collectAsStateWithLifecycle()
    val searchGrounding by aiViewModel.searchGroundingEnabled.collectAsStateWithLifecycle()
    val isRecordingVoice by aiViewModel.isRecordingVoice.collectAsStateWithLifecycle()
    val isSpeakingTts by aiViewModel.isSpeakingTts.collectAsStateWithLifecycle()
    val ttsError by aiViewModel.ttsError.collectAsStateWithLifecycle()
    val toolTimeline by aiViewModel.toolTimeline.collectAsStateWithLifecycle()
    val pendingAttachment by aiViewModel.pendingAttachment.collectAsStateWithLifecycle()
    val activeDocumentPayload by aiViewModel.activeDocumentPayload.collectAsStateWithLifecycle()

    var chatInput by remember { mutableStateOf("") }
    var attachMenuOpen by remember { mutableStateOf(false) }
    var imageToolActive by remember { mutableStateOf(false) }
    var autoAnalyzePickedDoc by remember { mutableStateOf(false) }
    var selectedAspect by remember { mutableStateOf(AspectRatio.LANDSCAPE_16x9) }
    var selectedImageSize by remember { mutableStateOf(ImageSize.SIZE_1K) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var permissionNotice by remember { mutableStateOf<String?>(null) }

    // Camera launcher via FileProvider (no CAMERA manifest permission needed)
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (saved && uri != null) {
            decodeScaledBitmapFromUri(context, uri)?.let { bmp ->
                aiViewModel.attachImage(bmp, "Camera Photo")
            } ?: run {
                permissionNotice = "Could not decode captured photo."
            }
        }
    }

    // Gallery Image -> Attach to Gemini Chat
    val chatImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            decodeScaledBitmapFromUri(context, it)?.let { bmp ->
                val name = resolveDisplayName(context, it) ?: "Gallery Image"
                aiViewModel.attachImage(bmp, name)
            }
        }
    }

    // Document / PDF / DOCX / XLSX / PPTX -> Attach or Structured Analyze
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val runImmediate = autoAnalyzePickedDoc
        autoAnalyzePickedDoc = false
        uri?.let {
            val mime = context.contentResolver.getType(it) ?: "application/pdf"
            val name = resolveDisplayName(context, it) ?: "Document"
            if (mime.startsWith("image/")) {
                decodeScaledBitmapFromUri(context, it)?.let { bmp ->
                    aiViewModel.attachImage(bmp, name)
                }
            } else {
                val bytes = context.contentResolver.openInputStream(it)?.use { stream -> stream.readBytes() }
                if (bytes != null) {
                    if (runImmediate) {
                        val prepared = DocumentTextExtractor.prepare(bytes, mime, name)
                        aiViewModel.analyzeDocumentInChat(prepared, chatInput.trim().ifBlank { null }, data)
                        chatInput = ""
                    } else {
                        aiViewModel.attachDocument(bytes, mime, name)
                    }
                }
            }
        }
    }

    // Video Clip -> Attach to Gemini Chat
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            val mime = context.contentResolver.getType(it) ?: "video/mp4"
            val name = resolveDisplayName(context, it) ?: "Video Clip"
            val bytes = context.contentResolver.openInputStream(it)?.use { stream -> stream.readBytes() }
            if (bytes != null) {
                aiViewModel.attachDocument(bytes, mime, name)
            }
        }
    }

    // Structured Receipt Scan -> Auto-extract card in chat
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            decodeScaledBitmapFromUri(context, it)?.let { bmp ->
                aiViewModel.analyzeReceiptInChat(bmp, data.displayCurrency.code)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionNotice = null
            aiViewModel.startVoiceCapture()
        } else {
            permissionNotice = "Microphone permission is required for voice queries."
        }
    }

    val liveContext = remember(data) { data.buildLiveAiContext() }

    val timeline = remember(data.aiMessages, toolTimeline) {
        var cursorMs = 0L
        val textEntries = data.aiMessages.mapIndexed { index, msg ->
            val rawMs = msg.createdAt?.toDate()?.time
            val effectiveMs = rawMs ?: maxOf(cursorMs + 1L, System.currentTimeMillis() - (data.aiMessages.size - index) * 10L)
            cursorMs = maxOf(cursorMs, effectiveMs)
            ChatTimelineEntry.TextMsg(
                record = msg,
                sortTimeMs = effectiveMs,
                stableKey = msg.id.ifBlank { "msg_${index}_$effectiveMs" }
            )
        }
        val toolEntries = toolTimeline.map { ChatTimelineEntry.ToolMsg(tool = it) }
        (textEntries + toolEntries).sortedBy { it.sortTimeMs }
    }

    LaunchedEffect(timeline.size, streamingReply != null) {
        val total = timeline.size + if (streamingReply != null) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val trimmedStart = chatInput.trimStart()
    val slashToken = remember(trimmedStart) {
        if (trimmedStart.startsWith("/") && !trimmedStart.contains(" ") && !trimmedStart.contains("\n")) {
            trimmedStart.lowercase()
        } else {
            null
        }
    }
    val filteredSlashCommands = remember(slashToken) {
        if (slashToken != null) {
            AiSlashCommand.entries.filter {
                it.command.startsWith(slashToken) || it.title.lowercase().contains(slashToken.removePrefix("/"))
            }
        } else emptyList()
    }
    val showSlashPalette = filteredSlashCommands.isNotEmpty()

    val triggerBriefing: () -> Unit = {
        if (!isSpeakingTts) {
            val briefing = "Your Net Worth is ${data.formatMoney(data.netWorthCents)}. " +
                "Your Overall Life Score is ${data.overallLifeScore} percent, with ${data.habitsDoneToday} of ${data.habits.size} habits completed today."
            aiViewModel.speakBriefing(briefing)
        }
    }

    val launchCameraCapture: () -> Unit = {
        runCatching {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(dir, "stride_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure { err ->
            permissionNotice = err.localizedMessage ?: "Unable to open camera."
        }
    }

    val handleAttachOption: (AttachOption) -> Unit = { option ->
        attachMenuOpen = false
        permissionNotice = null
        when (option) {
            AttachOption.CAMERA -> launchCameraCapture()
            AttachOption.IMAGE -> chatImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            AttachOption.DOCUMENT -> {
                autoAnalyzePickedDoc = false
                documentPicker.launch(DocumentTextExtractor.supportedOpenDocumentMimeTypes)
            }
            AttachOption.VIDEO -> videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            AttachOption.RECEIPT_EXTRACT -> receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }

    val executeSlashCommand: (AiSlashCommand) -> Unit = { cmd ->
        attachMenuOpen = false
        when (cmd) {
            AiSlashCommand.DECIDE -> {
                chatInput = "/decide Should I buy or prioritize "
            }
            AiSlashCommand.SORT_ITEMS -> {
                if (slashToken != null) chatInput = ""
                aiViewModel.sortAndScoreInChat("All Goals, Habits & Spend", data)
            }
            AiSlashCommand.ANALYZE_DOC -> {
                if (slashToken != null) chatInput = ""
                autoAnalyzePickedDoc = true
                documentPicker.launch(DocumentTextExtractor.supportedOpenDocumentMimeTypes)
            }
            AiSlashCommand.SMART_MATCH -> {
                chatInput = "/match "
            }
            AiSlashCommand.DEEP_RESEARCH -> {
                aiViewModel.toggleDeepThinking()
                if (slashToken != null) chatInput = ""
            }
            AiSlashCommand.WEB_SEARCH -> {
                aiViewModel.toggleSearchGrounding()
                if (slashToken != null) chatInput = ""
            }
            AiSlashCommand.IMAGE_GEN -> {
                imageToolActive = !imageToolActive
                if (slashToken != null) chatInput = ""
            }
            AiSlashCommand.SCAN_RECEIPT -> {
                if (slashToken != null) chatInput = ""
                receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            AiSlashCommand.VOICE_BRIEFING -> {
                if (slashToken != null) chatInput = ""
                triggerBriefing()
            }
            AiSlashCommand.LIVE_SIGNALS -> {
                if (slashToken != null) chatInput = ""
                aiViewModel.postSignalsSummaryInChat(data.alerts)
            }
            AiSlashCommand.WEEKLY_REPORT -> {
                if (slashToken != null) chatInput = ""
                onOpenWeeklyReport()
            }
        }
    }

    val submitComposer: () -> Unit = submit@{
        val raw = chatInput.trim()
        val hasAttachment = pendingAttachment != null
        if (raw.isEmpty() && !hasAttachment) return@submit

        attachMenuOpen = false
        val lower = raw.lowercase()

        when {
            lower == "/decide" -> {
                chatInput = ""
                aiViewModel.evaluateDecisionInChat(
                    question = "Review my current budget surplus, cashflow, and active 2027 goals: should I accelerate savings or hold cash right now?",
                    data = data
                )
            }
            lower.startsWith("/decide ") -> {
                val query = raw.substring(8).trim()
                if (query.isNotEmpty()) {
                    chatInput = ""
                    aiViewModel.evaluateDecisionInChat(query, data)
                }
            }
            lower == "/sort" -> {
                chatInput = ""
                aiViewModel.sortAndScoreInChat("All Goals, Habits & Spend", data)
            }
            lower.startsWith("/sort ") -> {
                val focus = raw.substring(6).trim().ifBlank { "Goals & Habits" }
                chatInput = ""
                aiViewModel.sortAndScoreInChat(focus, data)
            }
            lower == "/docs" || lower == "/doc" || lower == "/analyze" -> {
                val pendingDoc = (pendingAttachment as? ChatPendingAttachment.Document)?.payload
                if (pendingDoc != null) {
                    aiViewModel.clearPendingAttachment()
                    chatInput = ""
                    aiViewModel.analyzeDocumentInChat(pendingDoc, null, data)
                } else {
                    chatInput = ""
                    autoAnalyzePickedDoc = true
                    documentPicker.launch(DocumentTextExtractor.supportedOpenDocumentMimeTypes)
                }
            }
            lower == "/match" || lower.startsWith("/match ") -> {
                val query = if (lower.startsWith("/match ")) raw.substring(7).trim() else ""
                val imgBmp = (pendingAttachment as? ChatPendingAttachment.Image)?.bitmap
                if (imgBmp != null) aiViewModel.clearPendingAttachment()
                chatInput = ""
                aiViewModel.runSmartMatchInChat(query, imgBmp, data)
            }
            lower == "/deep" -> {
                aiViewModel.setDeepThinking(true)
                chatInput = ""
            }
            lower.startsWith("/deep ") -> {
                val query = raw.substring(6).trim()
                if ((query.isNotEmpty() || hasAttachment) && !isChatLoading) {
                    chatInput = ""
                    aiViewModel.sendAdvisorMessage(
                        prompt = query,
                        existingMessages = data.aiMessages,
                        liveContext = liveContext,
                        overrideDeepThinking = true
                    )
                }
            }
            lower == "/search" -> {
                aiViewModel.setSearchGrounding(true)
                chatInput = ""
            }
            lower.startsWith("/search ") -> {
                val query = raw.substring(8).trim()
                if ((query.isNotEmpty() || hasAttachment) && !isChatLoading) {
                    chatInput = ""
                    aiViewModel.sendAdvisorMessage(
                        prompt = query,
                        existingMessages = data.aiMessages,
                        liveContext = liveContext,
                        overrideSearch = true
                    )
                }
            }
            lower == "/image" || lower == "/images" -> {
                imageToolActive = true
                chatInput = ""
            }
            lower.startsWith("/image ") || lower.startsWith("/images ") -> {
                val promptText = raw.substringAfter(" ").trim()
                if (promptText.isNotEmpty()) {
                    val editBmp = (pendingAttachment as? ChatPendingAttachment.Image)?.bitmap
                    if (editBmp != null) aiViewModel.clearPendingAttachment()
                    chatInput = ""
                    aiViewModel.generateVisionBoardImage(
                        prompt = promptText,
                        aspectRatio = selectedAspect,
                        imageSize = selectedImageSize,
                        editSourceBitmap = editBmp
                    )
                    imageToolActive = false
                }
            }
            lower == "/receipt" -> {
                chatInput = ""
                receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            lower == "/briefing" -> {
                chatInput = ""
                triggerBriefing()
            }
            lower == "/signals" -> {
                chatInput = ""
                aiViewModel.postSignalsSummaryInChat(data.alerts)
            }
            lower == "/weekly" -> {
                chatInput = ""
                onOpenWeeklyReport()
            }
            imageToolActive && raw.isNotEmpty() -> {
                val editBmp = (pendingAttachment as? ChatPendingAttachment.Image)?.bitmap
                if (editBmp != null) aiViewModel.clearPendingAttachment()
                chatInput = ""
                aiViewModel.generateVisionBoardImage(
                    prompt = raw,
                    aspectRatio = selectedAspect,
                    imageSize = selectedImageSize,
                    editSourceBitmap = editBmp
                )
                imageToolActive = false
            }
            !isChatLoading -> {
                val pendingDoc = pendingAttachment as? ChatPendingAttachment.Document
                if (pendingDoc != null && raw.isEmpty()) {
                    aiViewModel.clearPendingAttachment()
                    aiViewModel.analyzeDocumentInChat(pendingDoc.payload, null, data)
                } else {
                    chatInput = ""
                    aiViewModel.sendAdvisorMessage(raw, data.aiMessages, liveContext)
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val hasBottomBar = maxWidth < 700.dp
        val imeBottomPx = WindowInsets.ime.getBottom(density)
        val navBottomPx = WindowInsets.navigationBars.getBottom(density)
        val bottomBarReservePx = with(density) { if (hasBottomBar) 88.dp.toPx() else 0f }
        val extraImePaddingDp = with(density) {
            (imeBottomPx - navBottomPx - bottomBarReservePx).coerceAtLeast(0f).toDp()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = extraImePaddingDp)
        ) {
            // Liquid Glass Gemini Chat Header
            ChatTopBar(
                alertCount = data.alerts.size,
                hasHistory = timeline.isNotEmpty(),
                isSpeakingTts = isSpeakingTts,
                deepThinking = deepThinking,
                searchGrounding = searchGrounding,
                imageToolActive = imageToolActive,
                onPostSignals = { aiViewModel.postSignalsSummaryInChat(data.alerts) },
                onSpeakBriefing = triggerBriefing,
                onOpenWeeklyReport = onOpenWeeklyReport,
                onClearChat = { aiViewModel.clearChatHistory(data.aiMessages) }
            )

            // Scrolling Conversation Feed
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (timeline.isEmpty() && streamingReply == null) {
                    item(key = "welcome_hero") {
                        ChatEmptyWelcomeState(
                            displayCurrencyCode = data.displayCurrency.code,
                            alertCount = data.alerts.size,
                            onPromptClick = { starter ->
                                aiViewModel.sendAdvisorMessage(starter, data.aiMessages, liveContext)
                            },
                            onOpenAttachMenu = { attachMenuOpen = true },
                            onCommandClick = { cmd ->
                                when (cmd) {
                                    AiSlashCommand.IMAGE_GEN -> {
                                        imageToolActive = true
                                        chatInput = "Minimalist luxury Nairobi apartment at golden hour"
                                    }
                                    AiSlashCommand.DEEP_RESEARCH -> aiViewModel.setDeepThinking(true)
                                    else -> executeSlashCommand(cmd)
                                }
                            }
                        )
                    }
                } else {
                    items(items = timeline, key = { it.stableKey }) { entry ->
                        when (entry) {
                            is ChatTimelineEntry.TextMsg -> {
                                val msg = entry.record
                                if (msg.role == "user") {
                                    UserChatBubble(
                                        text = msg.text,
                                        usedDeepThinking = msg.usedDeepThinking,
                                        usedSearch = msg.usedSearch
                                    )
                                } else {
                                    AssistantChatBubble(
                                        text = msg.text,
                                        usedDeepThinking = msg.usedDeepThinking,
                                        usedSearch = msg.usedSearch,
                                        isSpeaking = isSpeakingTts,
                                        onSpeakReply = { aiViewModel.speakBriefing(msg.text) }
                                    )
                                }
                            }

                            is ChatTimelineEntry.ToolMsg -> {
                                when (val tool = entry.tool) {
                                    is ChatToolItem.ImageResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = if (tool.isEdit) "/image Edit photo: ${tool.prompt}" else "/image ${tool.prompt}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Image Studio"
                                            )
                                            AssistantImageBubble(tool = tool)
                                        }
                                    }

                                    is ChatToolItem.ReceiptResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/receipt Scan receipt or screenshot",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Vision OCR"
                                            )
                                            AssistantReceiptBubble(
                                                tool = tool,
                                                currencyCode = data.displayCurrency.code,
                                                onApply = { parsed ->
                                                    onApplyParsedReceipt(
                                                        parsed.merchant,
                                                        parsed.amountMajor,
                                                        parsed.category,
                                                        parsed.txType
                                                    )
                                                    aiViewModel.clearReceiptState()
                                                    aiViewModel.removeToolItem(tool.id)
                                                }
                                            )
                                        }
                                    }

                                    is ChatToolItem.VideoResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/video ${tool.prompt}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Multimodal Video"
                                            )
                                            AssistantVideoBubble(tool = tool)
                                        }
                                    }

                                    is ChatToolItem.SignalsSummary -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/signals Check live rules engine",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Rules Engine"
                                            )
                                            AssistantSignalsBubble(alerts = tool.alerts)
                                        }
                                    }

                                    is ChatToolItem.DecisionResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/decide ${tool.question}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Decision Check"
                                            )
                                            AssistantDecisionBubble(tool = tool)
                                        }
                                    }

                                    is ChatToolItem.SortScoreResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/sort ${tool.focusArea}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Priority Scorer"
                                            )
                                            AssistantSortScoreBubble(tool = tool)
                                        }
                                    }

                                    is ChatToolItem.DocumentResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/docs Analyze ${tool.fileName}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = tool.formatLabel
                                            )
                                            AssistantDocumentBubble(
                                                tool = tool,
                                                onAskFollowUp = { q ->
                                                    chatInput = q
                                                }
                                            )
                                        }
                                    }

                                    is ChatToolItem.SmartMatchResult -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            UserChatBubble(
                                                text = "/match ${tool.queryLabel}",
                                                usedDeepThinking = false,
                                                usedSearch = false,
                                                customBadge = "Smart Match"
                                            )
                                            AssistantSmartMatchBubble(
                                                tool = tool,
                                                onNavigateToTab = onNavigateToTab
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                streamingReply?.let { partial ->
                    item(key = "streaming_bubble") {
                        StreamingAssistantBubble(
                            partialText = partial,
                            deepThinking = deepThinking
                        )
                    }
                }
            }

            // Notices, Floating Menus, and Liquid Glass Composer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ttsError?.let { err -> InlineChatNotice(text = err, color = StrideColors.AlertCoral) }
                permissionNotice?.let { notice -> InlineChatNotice(text = notice, color = StrideColors.WarningAmber) }
                chatError?.let { err -> InlineChatNotice(text = err, color = StrideColors.AlertCoral) }

                // "+" Add Media / Camera / Document Picker Drawer
                AnimatedVisibility(
                    visible = attachMenuOpen && !showSlashPalette,
                    enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                ) {
                    AttachMediaDrawer(
                        onSelectOption = handleAttachOption,
                        onClose = { attachMenuOpen = false }
                    )
                }

                // "/" Slash Commands Palette (for Gemini chat tools)
                AnimatedVisibility(
                    visible = showSlashPalette,
                    enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                ) {
                    SlashCommandsPalette(
                        commands = filteredSlashCommands,
                        deepThinking = deepThinking,
                        searchGrounding = searchGrounding,
                        imageToolActive = imageToolActive,
                        onSelectCommand = executeSlashCommand,
                        onClose = { chatInput = "" }
                    )
                }

                // Grounded Document Context Chip (when a PDF/DOCX/XLSX/PPTX is loaded for Q&A)
                AnimatedVisibility(visible = activeDocumentPayload != null && pendingAttachment == null) {
                    activeDocumentPayload?.let { doc ->
                        LiquidSubCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.InflowCyan.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Grounded in ${doc.formatLabel}: ${doc.fileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StrideColors.InflowCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { aiViewModel.clearActiveDocumentContext() },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear grounded file",
                                        tint = StrideColors.TextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                ChatComposerBar(
                    input = chatInput,
                    onInputChange = {
                        chatInput = it
                        if (it.startsWith("/")) attachMenuOpen = false
                    },
                    attachMenuOpen = attachMenuOpen,
                    onToggleAttachMenu = { attachMenuOpen = !attachMenuOpen },
                    onInsertSlash = {
                        attachMenuOpen = false
                        chatInput = if (chatInput.isBlank()) "/" else "/$chatInput"
                    },
                    pendingAttachment = pendingAttachment,
                    onAnalyzePendingDocument = { docAtt ->
                        aiViewModel.clearPendingAttachment()
                        aiViewModel.analyzeDocumentInChat(docAtt.payload, chatInput.trim().ifBlank { null }, data)
                        chatInput = ""
                    },
                    onClearAttachment = { aiViewModel.clearPendingAttachment() },
                    deepThinking = deepThinking,
                    onDisableDeepThinking = { aiViewModel.setDeepThinking(false) },
                    searchGrounding = searchGrounding,
                    onDisableSearch = { aiViewModel.setSearchGrounding(false) },
                    imageToolActive = imageToolActive,
                    onDisableImageTool = { imageToolActive = false },
                    selectedAspect = selectedAspect,
                    onSelectAspect = { selectedAspect = it },
                    selectedImageSize = selectedImageSize,
                    onSelectImageSize = { selectedImageSize = it },
                    isRecordingVoice = isRecordingVoice,
                    isChatLoading = isChatLoading,
                    onMicClick = {
                        if (isRecordingVoice) {
                            aiViewModel.stopVoiceCaptureAndSend(data.aiMessages, liveContext)
                        } else {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                aiViewModel.startVoiceCapture()
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    onSend = submitComposer
                )

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun LiquidGlassBubbleContainer(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape,
    topColor: Color,
    bottomColor: Color,
    borderBrush: Brush,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(colors = listOf(topColor, bottomColor)))
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0x1EFFFFFF), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(
                        width = (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                        height = (size.height * 0.36f).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                )
            }
            .border(1.dp, borderBrush, shape)
    ) {
        content()
    }
}

@Composable
private fun ChatTopBar(
    alertCount: Int,
    hasHistory: Boolean,
    isSpeakingTts: Boolean,
    deepThinking: Boolean,
    searchGrounding: Boolean,
    imageToolActive: Boolean,
    onPostSignals: () -> Unit,
    onSpeakBriefing: () -> Unit,
    onOpenWeeklyReport: () -> Unit,
    onClearChat: () -> Unit
) {
    val activeModeLabel = when {
        imageToolActive -> "Gemini + Nano Banana 2 · Image Mode"
        deepThinking && searchGrounding -> "Gemini Chatbot · Deep Research + Web"
        deepThinking -> "Gemini Chatbot · Deep Research"
        searchGrounding -> "Gemini Chatbot · Google Search"
        else -> "Gemini Chatbot · Live Context Synced"
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        cornerRadius = 20.dp,
        highlightBorder = deepThinking || searchGrounding || imageToolActive
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    StrideColors.StrideEmerald.copy(alpha = 0.25f),
                                    StrideColors.InflowCyan.copy(alpha = 0.16f)
                                )
                            )
                        )
                        .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = StrideColors.StrideEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Stride AI",
                        style = MaterialTheme.typography.titleMedium,
                        color = StrideColors.TextPrimary
                    )
                    Text(
                        text = activeModeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (deepThinking || searchGrounding || imageToolActive) {
                            StrideColors.StrideMint
                        } else {
                            StrideColors.TextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (alertCount > 0) {
                    LiquidSubCard(
                        modifier = Modifier.testTag("ai_signals_button"),
                        cornerRadius = 12.dp,
                        borderColor = StrideColors.WarningAmber.copy(alpha = 0.45f),
                        onClick = onPostSignals
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StrideColors.WarningAmber)
                            )
                            Text(
                                text = "$alertCount",
                                style = MaterialTheme.typography.labelMedium,
                                color = StrideColors.WarningAmber
                            )
                        }
                    }
                }

                LiquidSubCard(
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("speak_briefing_button"),
                    cornerRadius = 12.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.35f),
                    onClick = onSpeakBriefing
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (isSpeakingTts) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = StrideColors.StrideEmerald,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.VolumeUp,
                                contentDescription = "Speak financial briefing",
                                tint = StrideColors.StrideEmerald,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }

                LiquidSubCard(
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("weekly_review_button"),
                    cornerRadius = 12.dp,
                    onClick = onOpenWeeklyReport
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Assessment,
                            contentDescription = "Weekly review",
                            tint = StrideColors.TextPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                if (hasHistory) {
                    LiquidSubCard(
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("clear_ai_chat_button"),
                        cornerRadius = 12.dp,
                        onClick = onClearChat
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Clear AI chat",
                                tint = StrideColors.TextMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatEmptyWelcomeState(
    displayCurrencyCode: String,
    alertCount: Int,
    onPromptClick: (String) -> Unit,
    onOpenAttachMenu: () -> Unit,
    onCommandClick: (AiSlashCommand) -> Unit
) {
    val starters = listOf(
        "Where can I save more?",
        "Am I on pace for my 2027 goals?",
        "Analyze my spending"
    )
    val slashShortcuts = listOf(
        AiSlashCommand.DECIDE,
        AiSlashCommand.SORT_ITEMS,
        AiSlashCommand.ANALYZE_DOC,
        AiSlashCommand.SMART_MATCH,
        AiSlashCommand.DEEP_RESEARCH,
        AiSlashCommand.WEB_SEARCH,
        AiSlashCommand.IMAGE_GEN
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(
                            StrideColors.StrideEmerald.copy(alpha = 0.28f),
                            StrideColors.StrideDim
                        )
                    )
                )
                .border(1.5.dp, StrideColors.StrideEmerald.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = StrideColors.StrideMint,
                modifier = Modifier.size(28.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Chat with Gemini",
                style = MaterialTheme.typography.headlineSmall,
                color = StrideColors.TextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Live $displayCurrencyCode metrics & $alertCount active signals connected.\nTap + to attach camera photos, images, or PDFs. Type / for tools.",
                style = MaterialTheme.typography.bodySmall,
                color = StrideColors.TextSecondary,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "ASK STRIDE",
                style = MaterialTheme.typography.labelSmall,
                color = StrideColors.StrideEmerald,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            starters.forEach { s ->
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    onClick = { onPromptClick(s) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StrideColors.TextPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "SLASH TOOLS (/) & MEDIA INPUT (+)",
                style = MaterialTheme.typography.labelSmall,
                color = StrideColors.TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidSubCard(
                    cornerRadius = 14.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                    onClick = onOpenAttachMenu
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "+ Camera / Docs",
                            style = MaterialTheme.typography.labelMedium,
                            color = StrideColors.StrideMint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                slashShortcuts.forEach { cmd ->
                    LiquidSubCard(
                        cornerRadius = 14.dp,
                        borderColor = cmd.accent.copy(alpha = 0.35f),
                        onClick = { onCommandClick(cmd) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = cmd.icon,
                                contentDescription = null,
                                tint = cmd.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = cmd.command,
                                style = MaterialTheme.typography.labelMedium,
                                color = cmd.accent,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = cmd.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(
    text: String,
    usedDeepThinking: Boolean,
    usedSearch: Boolean,
    customBadge: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 4.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = shape,
            topColor = StrideColors.StrideEmerald.copy(alpha = 0.22f),
            bottomColor = Color(0x660B2618),
            borderBrush = Brush.linearGradient(
                listOf(
                    StrideColors.StrideMint.copy(alpha = 0.55f),
                    StrideColors.StrideEmerald.copy(alpha = 0.35f)
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (usedDeepThinking || usedSearch || customBadge != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        customBadge?.let { StatusPill(text = it, color = StrideColors.StrideMint) }
                        if (usedDeepThinking) StatusPill(text = "Deep Research", color = StrideColors.AccentViolet)
                        if (usedSearch) StatusPill(text = "Web Search", color = StrideColors.InflowCyan)
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StrideColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun AssistantChatBubble(
    text: String,
    usedDeepThinking: Boolean,
    usedSearch: Boolean,
    isSpeaking: Boolean,
    onSpeakReply: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.widthIn(max = 332.dp),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(
                    StrideColors.GlassBorderTop,
                    StrideColors.GlassEmeraldRim,
                    StrideColors.GlassBorderSubtle
                )
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "STRIDE AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.StrideEmerald
                        )
                        if (usedDeepThinking) StatusPill(text = "Deep Research", color = StrideColors.AccentViolet)
                        if (usedSearch) StatusPill(text = "Web Grounded", color = StrideColors.InflowCyan)
                    }

                    IconButton(
                        onClick = onSpeakReply,
                        enabled = !isSpeaking,
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Read response aloud",
                            tint = StrideColors.TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StrideColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    partialText: String,
    deepThinking: Boolean
) {
    val pulse by rememberInfiniteTransition(label = "stream_pulse").animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "stream_alpha"
    )
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.widthIn(max = 332.dp),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(StrideColors.StrideEmerald.copy(alpha = 0.65f), StrideColors.InflowCyan.copy(alpha = 0.35f))
            )
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulse)
                            .clip(CircleShape)
                            .background(StrideColors.StrideEmerald)
                    )
                    Text(
                        text = if (deepThinking) "STRIDE AI · DEEP RESEARCH" else "STRIDE AI · THINKING",
                        style = MaterialTheme.typography.labelSmall,
                        color = StrideColors.StrideEmerald
                    )
                }
                Text(
                    text = partialText.ifBlank {
                        if (deepThinking) "Reasoning deeply across your 2027 snapshot..." else "Analyzing your live metrics..."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = StrideColors.TextPrimary
                )
            }
        }
    }
}

@Composable
private fun AssistantImageBubble(tool: ChatToolItem.ImageResult) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(StrideColors.StrideEmerald.copy(alpha = 0.45f), StrideColors.GlassBorderSubtle)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "STRIDE AI · NANO BANANA 2",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrideColors.StrideEmerald
                )
                when (val imgState = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                            Text("Generating artwork...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }
                    is UiState.Success -> {
                        Image(
                            bitmap = imgState.data.asImageBitmap(),
                            contentDescription = "Generated vision board image: ${tool.prompt}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        )
                    }
                    is UiState.Error -> {
                        Text(imgState.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantReceiptBubble(
    tool: ChatToolItem.ReceiptResult,
    currencyCode: String,
    onApply: (com.example.data.ParsedReceiptData) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(StrideColors.StrideMint.copy(alpha = 0.45f), StrideColors.GlassBorderSubtle)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("STRIDE AI · RECEIPT EXTRACTOR", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideMint)
                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                            Text("Extracting merchant, amount & category...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }
                    is UiState.Success -> {
                        val parsed = state.data
                        Text("${parsed.merchant} · ${parsed.amountMajor} $currencyCode", style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideMint)
                        Text("${parsed.category} (${parsed.txType}) — ${parsed.summary}", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        Button(
                            onClick = { onApply(parsed) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StrideColors.StrideEmerald,
                                contentColor = StrideColors.AmoledBlack
                            )
                        ) {
                            Text("Log to Ledger", fontWeight = FontWeight.Bold)
                        }
                    }
                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantVideoBubble(tool: ChatToolItem.VideoResult) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(StrideColors.InflowCyan.copy(alpha = 0.45f), StrideColors.GlassBorderSubtle)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("STRIDE AI · VIDEO INSIGHTS", style = MaterialTheme.typography.labelSmall, color = StrideColors.InflowCyan)
                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.InflowCyan, strokeWidth = 2.dp)
                            Text("Analyzing uploaded clip...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }
                    is UiState.Success -> {
                        Text(state.data, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)
                    }
                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantSignalsBubble(alerts: List<StrideAlert>) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        val shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
        LiquidGlassBubbleContainer(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = shape,
            topColor = StrideColors.GlassCardTop,
            bottomColor = StrideColors.GlassCardBottom,
            borderBrush = Brush.linearGradient(
                listOf(StrideColors.WarningAmber.copy(alpha = 0.45f), StrideColors.GlassBorderSubtle)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("STRIDE AI · LIVE RULES ENGINE", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                    StatusPill(text = "${alerts.size} Signals", color = StrideColors.StrideMint)
                }
                if (alerts.isEmpty()) {
                    Text(
                        text = "All tracked budgets, goal trajectories, and habits are balanced right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                } else {
                    alerts.forEach { alert ->
                        val color = when (alert.severity) {
                            AlertSeverity.WARNING -> StrideColors.WarningAmber
                            AlertSeverity.INFO -> StrideColors.InflowCyan
                            AlertSeverity.SUCCESS -> StrideColors.StrideEmerald
                        }
                        LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = color.copy(alpha = 0.32f)) {
                            Text(alert.message, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall, color = color)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachMediaDrawer(
    onSelectOption: (AttachOption) -> Unit,
    onClose: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_attach_media_drawer"),
        cornerRadius = 22.dp,
        highlightBorder = true
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "INPUT MEDIA TO GEMINI CHAT",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrideColors.StrideEmerald
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close attach menu", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                }
            }

            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AttachOption.entries.forEach { option ->
                    LiquidSubCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(option.tag),
                        cornerRadius = 14.dp,
                        borderColor = option.accent.copy(alpha = 0.28f),
                        onClick = { onSelectOption(option) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(option.accent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(option.icon, contentDescription = null, tint = option.accent, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.title, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlashCommandsPalette(
    commands: List<AiSlashCommand>,
    deepThinking: Boolean,
    searchGrounding: Boolean,
    imageToolActive: Boolean,
    onSelectCommand: (AiSlashCommand) -> Unit,
    onClose: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_tools_palette"),
        cornerRadius = 22.dp,
        highlightBorder = true
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GEMINI SLASH COMMANDS (/)",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrideColors.StrideEmerald
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close slash commands", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                }
            }

            Column(
                modifier = Modifier
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                commands.forEach { cmd ->
                    val isActive = when (cmd) {
                        AiSlashCommand.DEEP_RESEARCH -> deepThinking
                        AiSlashCommand.WEB_SEARCH -> searchGrounding
                        AiSlashCommand.IMAGE_GEN -> imageToolActive
                        else -> false
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isActive) cmd.accent.copy(alpha = 0.16f) else Color.Transparent)
                            .border(
                                width = if (isActive) 1.dp else 0.dp,
                                color = if (isActive) cmd.accent.copy(alpha = 0.45f) else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectCommand(cmd) }
                            .testTag(cmd.tag)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cmd.accent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(cmd.icon, contentDescription = null, tint = cmd.accent, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cmd.title, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                            Text(
                                text = cmd.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(cmd.command, style = MaterialTheme.typography.labelMedium, color = cmd.accent, fontWeight = FontWeight.Bold)
                            if (isActive) {
                                Icon(Icons.Rounded.Check, contentDescription = "Active", tint = cmd.accent, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    input: String,
    onInputChange: (String) -> Unit,
    attachMenuOpen: Boolean,
    onToggleAttachMenu: () -> Unit,
    onInsertSlash: () -> Unit,
    pendingAttachment: ChatPendingAttachment?,
    onAnalyzePendingDocument: (ChatPendingAttachment.Document) -> Unit,
    onClearAttachment: () -> Unit,
    deepThinking: Boolean,
    onDisableDeepThinking: () -> Unit,
    searchGrounding: Boolean,
    onDisableSearch: () -> Unit,
    imageToolActive: Boolean,
    onDisableImageTool: () -> Unit,
    selectedAspect: AspectRatio,
    onSelectAspect: (AspectRatio) -> Unit,
    selectedImageSize: ImageSize,
    onSelectImageSize: (ImageSize) -> Unit,
    isRecordingVoice: Boolean,
    isChatLoading: Boolean,
    onMicClick: () -> Unit,
    onSend: () -> Unit
) {
    val plusRotation by animateFloatAsState(
        targetValue = if (attachMenuOpen) 45f else 0f,
        animationSpec = tween(180),
        label = "plus_rotation"
    )
    val hasActiveTools = deepThinking || searchGrounding || imageToolActive
    val placeholderText = when {
        isRecordingVoice -> "Listening... tap stop to transcribe & send"
        pendingAttachment != null -> "Ask Gemini about this ${if (pendingAttachment is ChatPendingAttachment.Image) "photo" else "file"}..."
        imageToolActive -> "Describe the 2027 image to generate or edit..."
        deepThinking -> "Ask Gemini a deep research question..."
        searchGrounding -> "Ask Gemini with live Google Search..."
        else -> "Message Gemini or type / for tools..."
    }

    val aspectOptions = listOf(
        "1:1" to AspectRatio.SQUARE_1x1,
        "16:9" to AspectRatio.LANDSCAPE_16x9,
        "9:16" to AspectRatio.PORTRAIT_9x16,
        "4:3" to AspectRatio.LANDSCAPE_4x3
    )
    val sizeOptions = listOf(
        "1K" to ImageSize.SIZE_1K,
        "2K" to ImageSize.SIZE_2K,
        "4K" to ImageSize.SIZE_4K
    )

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 26.dp,
        highlightBorder = hasActiveTools || isRecordingVoice || pendingAttachment != null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Attached Camera Photo / Gallery Image / Document Preview
            AnimatedVisibility(visible = pendingAttachment != null) {
                pendingAttachment?.let { att ->
                    LiquidSubCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pending_attachment_preview"),
                        cornerRadius = 14.dp,
                        borderColor = StrideColors.StrideEmerald.copy(alpha = 0.48f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (att) {
                                is ChatPendingAttachment.Image -> {
                                    Image(
                                        bitmap = att.bitmap.asImageBitmap(),
                                        contentDescription = att.label,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                    )
                                }
                                is ChatPendingAttachment.Document -> {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StrideColors.InflowCyan.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (att.payload.formatLabel == "VIDEO") Icons.Rounded.VideoFile else Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = StrideColors.InflowCyan,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = att.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StrideColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (imageToolActive && att is ChatPendingAttachment.Image) {
                                        "Ready as Nano Banana 2 edit reference"
                                    } else if (att is ChatPendingAttachment.Document) {
                                        "Tap Analyze or ask a question about this ${att.payload.formatLabel}"
                                    } else {
                                        "Attached for Gemini chatbot"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.StrideMint
                                )
                            }
                            if (att is ChatPendingAttachment.Document && att.payload.formatLabel != "VIDEO") {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(StrideColors.InflowCyan.copy(alpha = 0.22f))
                                        .border(1.dp, StrideColors.InflowCyan.copy(alpha = 0.55f), CircleShape)
                                        .clickable { onAnalyzePendingDocument(att) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "Analyze",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = StrideColors.InflowCyan
                                    )
                                }
                            }
                            IconButton(
                                onClick = onClearAttachment,
                                modifier = Modifier.size(28.dp).testTag("clear_attachment_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove attachment",
                                    tint = StrideColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Active Slash Mode Chips
            AnimatedVisibility(visible = hasActiveTools) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (deepThinking) {
                            ActiveToolChip("Deep Research", Icons.Rounded.Psychology, StrideColors.AccentViolet, onDisableDeepThinking)
                        }
                        if (searchGrounding) {
                            ActiveToolChip("Web Search", Icons.Rounded.Public, StrideColors.InflowCyan, onDisableSearch)
                        }
                        if (imageToolActive) {
                            ActiveToolChip("Image Studio", Icons.Rounded.Image, StrideColors.StrideEmerald, onDisableImageTool)
                        }
                    }

                    if (imageToolActive) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            aspectOptions.forEach { (label, ratio) ->
                                val selected = selectedAspect == ratio
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) StrideColors.StrideEmerald else StrideColors.SurfaceElevated)
                                        .clickable { onSelectAspect(ratio) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary
                                    )
                                }
                            }
                            sizeOptions.forEach { (label, sz) ->
                                val selected = selectedImageSize == sz
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) StrideColors.InflowCyan else StrideColors.SurfaceElevated)
                                        .clickable { onSelectImageSize(sz) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // "+" Add Camera / Image / Document button
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (attachMenuOpen) StrideColors.StrideEmerald else StrideColors.SurfaceElevated.copy(alpha = 0.78f))
                        .border(
                            1.dp,
                            if (attachMenuOpen) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                            CircleShape
                        )
                        .clickable(onClick = onToggleAttachMenu)
                        .testTag("ai_tools_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (attachMenuOpen) "Close attachment menu" else "Attach camera, image, or document",
                        tint = if (attachMenuOpen) StrideColors.AmoledBlack else StrideColors.StrideEmerald,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(plusRotation)
                    )
                }

                // "/" Slash Commands button
                if (input.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StrideColors.SurfaceElevated.copy(alpha = 0.78f))
                            .border(1.dp, StrideColors.GlassBorderSubtle, RoundedCornerShape(10.dp))
                            .clickable(onClick = onInsertSlash)
                            .testTag("ai_slash_trigger_button")
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "/",
                            style = MaterialTheme.typography.labelLarge,
                            color = StrideColors.StrideMint,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Clean borderless input field
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (input.isEmpty()) {
                        Text(
                            text = placeholderText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StrideColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = onInputChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_chat_input"),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = StrideColors.TextPrimary),
                        cursorBrush = SolidColor(StrideColors.StrideEmerald),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSend() })
                    )
                }

                // Voice Mic button
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRecordingVoice) StrideColors.AlertCoral.copy(alpha = 0.22f)
                            else StrideColors.SurfaceElevated.copy(alpha = 0.78f)
                        )
                        .border(
                            1.dp,
                            if (isRecordingVoice) StrideColors.AlertCoral else StrideColors.GlassBorderSubtle,
                            CircleShape
                        )
                        .clickable(onClick = onMicClick)
                        .testTag("ai_voice_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isRecordingVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isRecordingVoice) "Stop recording" else "Record voice query",
                        tint = if (isRecordingVoice) StrideColors.AlertCoral else StrideColors.StrideEmerald,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Send button
                val canSend = (input.isNotBlank() || pendingAttachment != null) && !isChatLoading
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) StrideColors.StrideEmerald else StrideColors.SurfaceElevated.copy(alpha = 0.78f)
                        )
                        .clickable(enabled = canSend, onClick = onSend)
                        .testTag("ai_chat_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isChatLoading && !imageToolActive) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = StrideColors.StrideEmerald,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (imageToolActive) Icons.Rounded.AutoAwesome else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) StrideColors.AmoledBlack else StrideColors.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveToolChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.45f), CircleShape)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        Icon(Icons.Rounded.Close, contentDescription = "Disable $label", tint = accent, modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun InlineChatNotice(text: String, color: Color) {
    LiquidSubCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 12.dp,
        borderColor = color.copy(alpha = 0.45f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            color = color
        )
    }
}

private fun resolveDisplayName(context: Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else null
        }
    }.getOrNull()
}

fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxDimPx: Int = 1600): Bitmap? {
    return runCatching {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.isMutableRequired = true
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > maxDimPx) {
                    val scale = maxDimPx.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val maxSide = maxOf(raw.width, raw.height)
        if (maxSide > maxDimPx) {
            val scale = maxDimPx.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * scale).toInt().coerceAtLeast(1),
                (raw.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
    }.getOrNull()
}

fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? = decodeScaledBitmapFromUri(context, uri)

