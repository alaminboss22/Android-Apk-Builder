package com.example.ui.chat

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AiToolCategory
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChatMessageItem
import com.example.domain.model.MessageRole
import com.example.domain.model.PromptLogic
import com.example.domain.model.ThemeMode
import com.example.ui.theme.AiMatrixTheme
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.ErrorStateCard
import com.example.ui.theme.GlassCard
import com.example.ui.theme.MarkdownCodeText
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme
import com.example.ui.theme.PricingBadge
import com.example.ui.theme.SearchableModelPickerSheet
import com.example.ui.theme.SkeletonLoaderCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

@Composable
fun ChatRoute(
    viewModel: ChatViewModel,
    onOpenTool: (AiToolCategory) -> Unit = {},
    onShowSnackbar: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    ChatScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onOpenTool = onOpenTool,
        onExportTxt = {
            val export = viewModel.buildExportText()
            if (export.isBlank()) {
                onShowSnackbar("No messages to export")
            } else {
                scope.launch {
                    val uri = writeExportTxt(context, export)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "AI MATRIX Chat Export")
                        if (uri != null) {
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } else {
                            putExtra(Intent.EXTRA_TEXT, export)
                        }
                    }
                    try {
                        context.startActivity(Intent.createChooser(intent, "Export TXT"))
                    } catch (_: Exception) {
                        onShowSnackbar(if (state.preferences.language == AppLanguage.BANGLA) "শেয়ার অ্যাপ পাওয়া যায়নি" else "No app available to share TXT")
                    }
                }
            }
        },
        onExportPdf = {
            val export = viewModel.buildExportText()
            if (export.isBlank()) {
                onShowSnackbar("No messages to export")
            } else {
                scope.launch {
                    val pdfUri = writeExportPdf(context, "AI MATRIX Chat Export", export)
                    if (pdfUri != null) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_SUBJECT, "AI MATRIX Chat Export.pdf")
                            putExtra(Intent.EXTRA_STREAM, pdfUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, "Export PDF"))
                        } catch (_: Exception) {
                            onShowSnackbar(if (state.preferences.language == AppLanguage.BANGLA) "PDF শেয়ার অ্যাপ পাওয়া যায়নি" else "No app available to share PDF")
                        }
                    } else {
                        onShowSnackbar("Failed to generate PDF")
                    }
                }
            }
        },
        onShowSnackbar = onShowSnackbar
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    onOpenTool: (AiToolCategory) -> Unit = {},
    onExportTxt: () -> Unit,
    onExportPdf: () -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = state.preferences.language == AppLanguage.BANGLA
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val isImeVisible = WindowInsets.isImeVisible

    var showModelSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showSystemPromptDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPlusMenu by remember { mutableStateOf(false) }

    // Camera capture URI holder
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    // Distinguish whether requested mic permission is for Voice Chat Conversation vs capsule dictation
    var pendingMicForConversation by remember { mutableStateOf(false) }

    // Hold active SpeechRecognizer so Stop works immediately
    var activeRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    // Text-to-Speech engine for Voice Conversation readout
    val tts = remember(context) {
        lateinit var instance: TextToSpeech
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance.language = Locale.forLanguageTag(if (isBn) "bn-BD" else "en-US")
            }
        }
        instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                onEvent(ChatEvent.SetVoiceStage(VoiceChatStage.IDLE))
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onEvent(ChatEvent.SetVoiceStage(VoiceChatStage.IDLE))
            }
        })
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecognizer?.destroy()
            tts.stop()
            tts.shutdown()
        }
    }

    // Trigger TTS playback when Voice Conversation receives an AI response
    LaunchedEffect(state.pendingTtsEventId, state.pendingTtsText) {
        val textToSpeak = state.pendingTtsText
        if (!textToSpeak.isNullOrBlank()) {
            onEvent(ChatEvent.ConsumePendingTts)
            val cleanForSpeech = textToSpeak
                .replace(Regex("```[\\s\\S]*?```"), " code block ")
                .replace(Regex("[#*_`]"), "")
                .take(3_500)
            tts.language = Locale.forLanguageTag(if (isBn) "bn-BD" else "en-US")
            tts.speak(cleanForSpeech, TextToSpeech.QUEUE_FLUSH, null, "aimatrix_voice_chat")
        }
    }

    val startSpeechCapture: (Boolean) -> Unit = { conversationMode ->
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onShowSnackbar(
                if (isBn) "ডিভাইসে Speech-to-Text সাপোর্ট পাওয়া যায়নি"
                else "Speech-to-Text is not available on this device"
            )
            onEvent(ChatEvent.StopVoiceMode)
        } else {
            activeRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            activeRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (conversationMode) {
                        onEvent(ChatEvent.SetVoiceStage(VoiceChatStage.LISTENING))
                    } else {
                        onEvent(ChatEvent.SetDictating(true))
                    }
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    if (!conversationMode) onEvent(ChatEvent.SetDictating(false))
                }
                override fun onError(error: Int) {
                    recognizer.destroy()
                    if (activeRecognizer === recognizer) activeRecognizer = null
                    onEvent(ChatEvent.StopVoiceMode)
                    onShowSnackbar(
                        if (isBn) "ভয়েস ইনপুট ত্রুটি ($error)" else "Voice input failed ($error)"
                    )
                }
                override fun onResults(results: Bundle?) {
                    val heard = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    recognizer.destroy()
                    if (activeRecognizer === recognizer) activeRecognizer = null
                    if (conversationMode) {
                        onEvent(ChatEvent.SubmitVoiceTranscript(heard))
                    } else {
                        onEvent(ChatEvent.AppendDictationTranscript(heard))
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isBn) "bn-BD" else "en-US")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechCapture(pendingMicForConversation)
        } else {
            onEvent(ChatEvent.StopVoiceMode)
            onShowSnackbar(
                if (isBn) "ভয়েস চ্যাটের জন্য মাইক্রোফোন অনুমতি প্রয়োজন"
                else "Microphone permission is required for Voice Chat"
            )
        }
    }

    val requestVoiceCapture: (Boolean) -> Unit = { conversationMode ->
        pendingMicForConversation = conversationMode
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startSpeechCapture(conversationMode)
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = decodeScaledBitmap(context, uri, maxDim = 1024)
            onEvent(ChatEvent.AttachImage(bmp))
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            val bmp = decodeScaledBitmap(context, uri, maxDim = 1024)
            onEvent(ChatEvent.AttachImage(bmp))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempCameraUri(context)
            if (uri != null) {
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }
        } else {
            onShowSnackbar(
                if (isBn) "ছবি তুলতে ক্যামেরার অনুমতি প্রয়োজন"
                else "Camera permission is required to take photos"
            )
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.txt"
            when {
                mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", true) -> {
                    val bytes = try {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } catch (_: Exception) { null }
                    if (bytes != null && bytes.size <= 15 * 1024 * 1024) {
                        onEvent(ChatEvent.AttachPdf(name, bytes))
                    } else {
                        onShowSnackbar(if (isBn) "PDF ফাইল ১৫MB এর বেশি" else "PDF file exceeds 15MB")
                    }
                }
                mime.contains("wordprocessingml", ignoreCase = true) || name.endsWith(".docx", true) -> {
                    val extracted = readDocxFromUri(context, uri)
                    if (extracted.isNotBlank()) {
                        onEvent(ChatEvent.AttachDocument(name, extracted))
                    } else {
                        onShowSnackbar(if (isBn) "DOCX পড়া যায়নি" else "Could not extract DOCX text")
                    }
                }
                else -> {
                    val text = readTextFromUri(context, uri)
                    onEvent(ChatEvent.AttachDocument(name, text))
                }
            }
        }
    }

    // Automatically scroll to the latest message when messages update OR Android keyboard opens
    LaunchedEffect(state.displayedMessages.size, state.streamingText, isImeVisible) {
        if (state.displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem((state.displayedMessages.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixTheme.colors.capsuleBg)
    ) {
        // Top Header & Controls
        Surface(
            color = MatrixTheme.colors.capsuleSurface,
            border = BorderStroke(0.5.dp, MatrixTheme.colors.border)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        onClick = { showModelSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MatrixTheme.colors.capsuleHover,
                        border = BorderStroke(0.5.dp, MatrixTheme.colors.border),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("model_switcher_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.isMultiModelMode) {
                                        if (isBn) "মাল্টি-মডেল (${state.compareModelIds.size})" else "Multi-Model (${state.compareModelIds.size})"
                                    } else {
                                        state.selectedModel.displayName
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MatrixTheme.colors.capsuleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.selectedModel.customProviderLabel
                                            ?: state.selectedModel.providerType.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MatrixTheme.colors.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    PricingBadge(tier = state.selectedModel.pricingTier, isBn = isBn)
                                }
                            }
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Select model",
                                tint = MatrixTheme.colors.accent
                            )
                        }
                    }

                    Row {
                        IconButton(
                            onClick = { showHistorySheet = true },
                            modifier = Modifier.testTag("chat_history_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = "Chat history",
                                tint = MatrixTheme.colors.capsuleText
                            )
                        }
                        IconButton(
                            onClick = { showExportDialog = true },
                            modifier = Modifier.testTag("chat_export_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Export chat",
                                tint = MatrixTheme.colors.capsuleText
                            )
                        }
                        IconButton(
                            onClick = { onEvent(ChatEvent.StartNewChat) },
                            modifier = Modifier.testTag("new_chat_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddComment,
                                contentDescription = "New chat",
                                tint = MatrixTheme.colors.accent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Mode toggles row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = state.isMultiModelMode,
                            onClick = { onEvent(ChatEvent.ToggleMultiModelMode(!state.isMultiModelMode)) },
                            label = {
                                Text(if (isBn) "মাল্টি-মডেল" else "Multi-Model")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MatrixTheme.colors.capsuleBg,
                                labelColor = MatrixTheme.colors.capsuleText,
                                iconColor = MatrixTheme.colors.capsuleText,
                                selectedContainerColor = MatrixTheme.colors.accent.copy(alpha = 0.28f),
                                selectedLabelColor = MatrixTheme.colors.capsuleText
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.isTemporaryChat,
                            onClick = { onEvent(ChatEvent.ToggleTemporaryChat(!state.isTemporaryChat)) },
                            label = {
                                Text(if (isBn) "টেম্পোরারি" else "Temporary")
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MatrixTheme.colors.capsuleBg,
                                labelColor = MatrixTheme.colors.capsuleText,
                                iconColor = MatrixTheme.colors.capsuleText,
                                selectedContainerColor = MatrixTheme.colors.capsuleHover,
                                selectedLabelColor = MatrixTheme.colors.capsuleText
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { showSystemPromptDialog = true },
                            label = {
                                Text(if (isBn) "সিস্টেম প্রম্পট" else "System Prompt")
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MatrixTheme.colors.capsuleBg,
                                labelColor = MatrixTheme.colors.capsuleText
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Messages Thread - height shrinks automatically when Android IME opens
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MatrixTheme.colors.capsuleBg),
            contentPadding = PaddingValues(MatrixTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.displayedMessages.isEmpty() && !state.isGenerating && state.errorMessage == null) {
                item(key = "empty_chat") {
                    EmptyStateCard(
                        icon = Icons.Outlined.AddComment,
                        title = if (isBn) "নতুন AI কথোপকথন শুরু করুন" else "Start a new AI conversation",
                        subtitle = if (isBn) {
                            "যেকোনো প্রশ্ন লিখুন, প্লাস (+) মেনু থেকে ফাইল/ছবি/ক্যামেরা বা ভয়েস চ্যাট ব্যবহার করুন।"
                        } else {
                            "Ask anything, tap + for attachments & tools, or tap the Voice Chat icon for live voice conversation."
                        }
                    )
                }
            }

            items(state.displayedMessages, key = { it.id }) { msg ->
                ChatBubbleCard(
                    message = msg,
                    isBn = isBn,
                    onCopy = {
                        clipboard.setText(AnnotatedString(msg.content))
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onShowSnackbar(if (isBn) "ক্লিপবোর্ডে কপি হয়েছে" else "Copied to clipboard")
                    },
                    onCopyCode = { code ->
                        clipboard.setText(AnnotatedString(code))
                        onShowSnackbar(if (isBn) "কোড কপি হয়েছে" else "Code copied")
                    },
                    onRegenerate = if (msg.role == MessageRole.MODEL) {
                        { onEvent(ChatEvent.RegenerateLast) }
                    } else null
                )
            }

            if (state.isMultiModelMode && state.multiModelResults.isNotEmpty()) {
                item(key = "multi_model_live") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.multiModelResults.forEach { res ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                borderColor = MatrixTheme.colors.accent.copy(alpha = 0.5f)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MatrixBadge(text = res.modelSpec.displayName)
                                    if (!res.isLoading) {
                                        Text(
                                            text = "${res.latencyMs} ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MatrixTheme.colors.textSecondary
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                if (res.isLoading) {
                                    SkeletonLoaderCard(lines = 2)
                                } else if (res.error != null) {
                                    Text(res.error, color = MatrixTheme.colors.error)
                                } else {
                                    MarkdownCodeText(
                                        markdown = res.text,
                                        isBn = isBn,
                                        onCopyCode = { code ->
                                            clipboard.setText(AnnotatedString(code))
                                            onShowSnackbar(if (isBn) "কোড কপি হয়েছে" else "Code copied")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.isGenerating && !state.isMultiModelMode) {
                item(key = "streaming_card") {
                    if (state.streamingText.isBlank()) {
                        SkeletonLoaderCard(lines = 3)
                    } else {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = MatrixTheme.colors.accent.copy(alpha = 0.6f)
                        ) {
                            MatrixBadge(
                                text = "${state.selectedModel.displayName} • ${
                                    if (isBn) state.thinkingSupport.effectiveMode.labelBn
                                    else state.thinkingSupport.effectiveMode.labelEn
                                }"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            MarkdownCodeText(
                                markdown = state.streamingText,
                                isBn = isBn,
                                onCopyCode = { code ->
                                    clipboard.setText(AnnotatedString(code))
                                }
                            )
                        }
                    }
                }
            }

            if (state.errorMessage != null) {
                item(key = "chat_error") {
                    ErrorStateCard(
                        title = if (isBn) "AI অনুরোধ ব্যর্থ হয়েছে" else "AI Request Failed",
                        message = state.errorMessage,
                        retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                        onRetry = {
                            onEvent(ChatEvent.ClearError)
                            onEvent(ChatEvent.RegenerateLast)
                        }
                    )
                }
            }
        }

        // Live Voice Conversation Status Bar
        VoiceConversationStatusBanner(
            voiceStage = state.voiceChatStage,
            isDictating = state.isDictating,
            isBn = isBn,
            onStopSpeakingOrListening = {
                activeRecognizer?.stopListening()
                activeRecognizer?.destroy()
                activeRecognizer = null
                tts.stop()
                onEvent(ChatEvent.StopVoiceMode)
            },
            onDismissVoiceMode = {
                activeRecognizer?.destroy()
                activeRecognizer = null
                tts.stop()
                onEvent(ChatEvent.StopVoiceMode)
            }
        )

        // Removable Attachment / Web Search Previews
        AttachmentPreviewBar(
            attachedImage = state.attachedImage,
            attachedDocName = state.attachedDocName,
            isWebSearchEnabled = state.isWebSearchEnabled,
            isBn = isBn,
            onRemoveImage = { onEvent(ChatEvent.AttachImage(null)) },
            onRemoveDoc = {
                onEvent(ChatEvent.AttachDocument(null, null))
                onEvent(ChatEvent.AttachPdf(null, null))
            },
            onDisableWebSearch = { onEvent(ChatEvent.ToggleWebSearch(false)) }
        )

        // Thinking Mode Selector directly above the Pure Black Capsule
        ThinkingModeSelectorBar(
            selectedMode = state.thinkingMode,
            thinkingSupport = state.thinkingSupport,
            isBn = isBn,
            onSelectMode = { mode ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onEvent(ChatEvent.SelectThinkingMode(mode))
            }
        )

        // Pure Black Capsule Chat Box:
        // [ + ] [ Message Input ] [ Voice Chat Icon ] [ Dynamic Action Button ]
        PureBlackCapsuleComposer(
            promptInput = state.promptInput,
            actionMode = state.composerActionMode,
            isVoiceChatActive = state.voiceChatStage != VoiceChatStage.IDLE,
            isDictating = state.isDictating,
            onInputChange = { onEvent(ChatEvent.UpdateInput(it)) },
            onOpenPlusMenu = { showPlusMenu = true },
            onVoiceChatClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (state.voiceChatStage != VoiceChatStage.IDLE) {
                    activeRecognizer?.destroy()
                    activeRecognizer = null
                    tts.stop()
                    onEvent(ChatEvent.StopVoiceMode)
                } else {
                    tts.stop()
                    requestVoiceCapture(true)
                }
            },
            onMicDictateClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (state.isDictating) {
                    activeRecognizer?.stopListening()
                    onEvent(ChatEvent.SetDictating(false))
                } else {
                    requestVoiceCapture(false)
                }
            },
            onSendClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEvent(ChatEvent.SendMessage)
            },
            onStopClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onEvent(ChatEvent.StopGeneration)
            }
        )
    }

    if (showPlusMenu) {
        PlusMenuBottomSheet(
            isBn = isBn,
            isWebSearchEnabled = state.isWebSearchEnabled,
            onSelectOption = { option ->
                when (option) {
                    PlusMenuOption.UPLOAD_IMAGE -> imagePicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                    PlusMenuOption.UPLOAD_FILE -> filePicker.launch(
                        arrayOf(
                            "application/pdf",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "text/plain",
                            "*/*"
                        )
                    )
                    PlusMenuOption.CAMERA -> {
                        val hasCam = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            val uri = createTempCameraUri(context)
                            if (uri != null) {
                                pendingCameraUri = uri
                                cameraLauncher.launch(uri)
                            }
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                    PlusMenuOption.WEB_SEARCH -> onEvent(ChatEvent.ToggleWebSearch(!state.isWebSearchEnabled))
                    PlusMenuOption.CREATE_IMAGE -> onOpenTool(AiToolCategory.IMAGE)
                    PlusMenuOption.CREATE_VIDEO -> onOpenTool(AiToolCategory.VIDEO)
                    PlusMenuOption.CODING -> onOpenTool(AiToolCategory.CODING)
                    PlusMenuOption.VOICE -> onOpenTool(AiToolCategory.VOICE)
                }
            },
            onDismiss = { showPlusMenu = false }
        )
    }

    if (showModelSheet) {
        SearchableModelPickerSheet(
            models = state.availableModels.filter { !it.supportsImageGen },
            selectedModelId = state.selectedModelId,
            multiSelect = state.isMultiModelMode,
            selectedMultiIds = state.compareModelIds,
            isBn = isBn,
            isRefreshing = state.isRefreshingModels,
            onRefreshModels = { onEvent(ChatEvent.RefreshModels) },
            onSelectModel = { spec -> onEvent(ChatEvent.SelectModel(spec.id)) },
            onToggleMultiModel = { spec -> onEvent(ChatEvent.ToggleCompareModel(spec.id)) },
            onDismiss = { showModelSheet = false }
        )
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            containerColor = MatrixTheme.colors.glassSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isBn) "চ্যাট ইতিহাস ও অনুসন্ধান" else "Chat History & Search",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
                OutlinedTextField(
                    value = state.historySearchQuery,
                    onValueChange = { onEvent(ChatEvent.UpdateHistorySearch(it)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    placeholder = { Text(if (isBn) "ইতিহাস খুঁজুন..." else "Search conversations...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val convList = state.filteredConversations
                if (convList.isEmpty()) {
                    Text(
                        text = if (isBn) "কোনো কথোপকথন পাওয়া যায়নি" else "No conversations found",
                        color = MatrixTheme.colors.textSecondary
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(convList.take(25), key = { it.id }) { conv ->
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    onEvent(ChatEvent.OpenConversation(conv.id))
                                    showHistorySheet = false
                                }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MatrixTheme.colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${conv.providerName} • ${conv.modelId} • ${conv.messageCount} msgs",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MatrixTheme.colors.textSecondary
                                        )
                                    }
                                    IconButton(onClick = { onEvent(ChatEvent.DeleteConversation(conv.id)) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chat")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(if (isBn) "চ্যাট এক্সপোর্ট করুন" else "Export Conversation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            onExportPdf()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_pdf_btn")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isBn) "PDF হিসেবে এক্সপোর্ট করুন" else "Export as PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            onExportTxt()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("export_txt_btn")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isBn) "TXT হিসেবে এক্সপোর্ট করুন" else "Export as TXT")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(if (isBn) "বন্ধ করুন" else "Close")
                }
            }
        )
    }

    if (showSystemPromptDialog) {
        var draft by remember(state.systemPrompt) { mutableStateOf(state.systemPrompt) }
        AlertDialog(
            onDismissRequest = { showSystemPromptDialog = false },
            title = { Text(if (isBn) "কাস্টম সিস্টেম প্রম্পট" else "Custom System Prompt") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEvent(ChatEvent.UpdateSystemPrompt(draft))
                        showSystemPromptDialog = false
                    }
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSystemPromptDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatBubbleCard(
    message: ChatMessageItem,
    isBn: Boolean,
    onCopy: () -> Unit,
    onCopyCode: (String) -> Unit,
    onRegenerate: (() -> Unit)?
) {
    val isUser = message.role == MessageRole.USER
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isUser) {
            MatrixTheme.colors.primary.copy(alpha = 0.55f)
        } else {
            MatrixTheme.colors.border
        },
        backgroundColor = if (isUser) {
            MatrixTheme.colors.primary.copy(alpha = 0.16f)
        } else {
            MatrixTheme.colors.capsuleSurface
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatrixBadge(
                text = if (isUser) {
                    if (isBn) "আপনি" else "You"
                } else {
                    "${message.providerName} • ${message.modelId}" +
                        if (message.isHighThinking) " (HIGH)" else ""
                },
                color = if (isUser) MatrixTheme.colors.primary else MatrixTheme.colors.accent
            )
            Row {
                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy response",
                        tint = MatrixTheme.colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (onRegenerate != null) {
                    IconButton(onClick = onRegenerate) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Regenerate response",
                            tint = MatrixTheme.colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        if (!message.attachmentSummary.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Attachment: ${message.attachmentSummary}",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.accent
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        MarkdownCodeText(
            markdown = message.content,
            isBn = isBn,
            onCopyCode = onCopyCode
        )
    }
}

private fun createTempCameraUri(context: Context): Uri? {
    return try {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
}

private fun readDocxFromUri(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val xml = zis.bufferedReader().readText()
                        return PromptLogic.extractTextFromWordXml(xml)
                    }
                    entry = zis.nextEntry
                }
            }
            ""
        }.orEmpty()
    } catch (_: Exception) {
        ""
    }
}

private suspend fun writeExportTxt(context: Context, text: String): Uri? = withContext(Dispatchers.IO) {
    try {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "aimatrix_chat_${System.currentTimeMillis()}.txt")
        file.writeText(text)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    }
}

private suspend fun writeExportPdf(
    context: Context,
    title: String,
    contentText: String
): Uri? = withContext(Dispatchers.IO) {
    val pdf = PdfDocument()
    try {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40
        val usableWidth = pageWidth - margin * 2

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 18f
            isFakeBoldText = true
            color = android.graphics.Color.BLACK
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 11.5f
            color = android.graphics.Color.DKGRAY
        }

        val layout = StaticLayout.Builder.obtain(
            contentText,
            0,
            contentText.length,
            bodyPaint,
            usableWidth
        ).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .build()

        var lineIdx = 0
        var pageNum = 1
        while (lineIdx < layout.lineCount) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum++).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            var y = margin.toFloat()
            if (pageNum == 2) {
                canvas.drawText(title, margin.toFloat(), y + 16f, titlePaint)
                y += 38f
            }

            val startTop = layout.getLineTop(lineIdx)
            val maxBottom = pageHeight - margin
            while (lineIdx < layout.lineCount) {
                val lineBottom = layout.getLineBottom(lineIdx) - startTop + y
                if (lineBottom > maxBottom && lineIdx > 0) break
                val lineStart = layout.getLineStart(lineIdx)
                val lineEnd = layout.getLineEnd(lineIdx)
                val lineText = contentText.substring(lineStart, lineEnd).trimEnd('\n', '\r')
                val baseline = layout.getLineBaseline(lineIdx) - startTop + y
                canvas.drawText(lineText, margin.toFloat(), baseline, bodyPaint)
                lineIdx++
            }
            pdf.finishPage(page)
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "aimatrix_chat_${System.currentTimeMillis()}.pdf")
        file.outputStream().use { out -> pdf.writeTo(out) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    } catch (_: Exception) {
        null
    } finally {
        pdf.close()
    }
}

private fun decodeScaledBitmap(
    context: Context,
    uri: Uri,
    maxDim: Int
): Bitmap? {
    return try {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
        val ratio = minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height, 1f)
        if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                raw,
                (raw.width * ratio).toInt().coerceAtLeast(1),
                (raw.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            raw
        }
    } catch (_: Exception) {
        null
    }
}

private fun readTextFromUri(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader().readText().take(20_000)
        }.orEmpty()
    } catch (_: Exception) {
        ""
    }
}

@Preview(name = "Chat Dark")
@Composable
private fun ChatDarkPreview() {
    AiMatrixTheme(themeMode = ThemeMode.DARK) {
        ChatScreen(
            state = ChatUiState(),
            onEvent = {},
            onExportTxt = {},
            onExportPdf = {},
            onShowSnackbar = {}
        )
    }
}

@Preview(name = "Chat Light")
@Composable
private fun ChatLightPreview() {
    AiMatrixTheme(themeMode = ThemeMode.LIGHT) {
        ChatScreen(
            state = ChatUiState(),
            onEvent = {},
            onExportTxt = {},
            onExportPdf = {},
            onShowSnackbar = {}
        )
    }
}
