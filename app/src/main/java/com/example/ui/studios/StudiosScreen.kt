package com.example.ui.studios

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.domain.model.AppLanguage
import com.example.domain.model.ModelSpec
import com.example.domain.model.ThemeMode
import com.example.ui.theme.AiMatrixTheme
import com.example.ui.theme.ErrorStateCard
import com.example.ui.theme.GlassCard
import com.example.ui.theme.MarkdownCodeText
import com.example.ui.theme.MatrixActionButton
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme
import com.example.ui.theme.PricingBadge
import com.example.ui.theme.SearchableModelPickerSheet
import com.example.ui.theme.SkeletonLoaderCard
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun StudiosRoute(
    viewModel: StudiosViewModel,
    initialTab: StudioTab? = null,
    onShowSnackbar: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    androidx.compose.runtime.LaunchedEffect(initialTab) {
        if (initialTab != null) {
            viewModel.onEvent(StudiosEvent.SelectTab(initialTab))
        }
    }

    StudiosScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onSaveImage = { bmp ->
            scope.launch {
                val res = viewModel.saveBitmapToGallery(context, bmp)
                res.fold(
                    onSuccess = { name -> onShowSnackbar("Saved: $name") },
                    onFailure = { err -> onShowSnackbar(err.localizedMessage ?: "Save failed") }
                )
            }
        },
        onShowSnackbar = onShowSnackbar
    )
}

@Composable
fun StudiosScreen(
    state: StudiosUiState,
    onEvent: (StudiosEvent) -> Unit,
    onSaveImage: (android.graphics.Bitmap) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = state.preferences.language == AppLanguage.BANGLA

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixTheme.colors.background),
        contentPadding = PaddingValues(MatrixTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(MatrixTheme.spacing.md)
    ) {
        item(key = "studios_tabs") {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val tabs = listOf(
                    StudioTab.IMAGE to (if (isBn) "ইমেজ" else "Image"),
                    StudioTab.VIDEO to (if (isBn) "ভিডিও" else "Video"),
                    StudioTab.VOICE to (if (isBn) "ভয়েস" else "Voice")
                )
                tabs.forEachIndexed { idx, (tab, label) ->
                    SegmentedButton(
                        selected = state.activeTab == tab,
                        onClick = { onEvent(StudiosEvent.SelectTab(tab)) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("studio_tab_${tab.name.lowercase()}")
                    ) {
                        Text(label)
                    }
                }
            }
        }

        when (state.activeTab) {
            StudioTab.IMAGE -> item(key = "image_studio") {
                ImageStudioContent(state = state, isBn = isBn, onEvent = onEvent, onSaveImage = onSaveImage)
            }
            StudioTab.VIDEO -> item(key = "video_studio") {
                VideoStudioContent(state = state, isBn = isBn, onEvent = onEvent, onShowSnackbar = onShowSnackbar)
            }
            StudioTab.VOICE -> item(key = "voice_studio") {
                VoiceStudioContent(
                    state = state,
                    isBn = isBn,
                    onEvent = onEvent,
                    onShowSnackbar = onShowSnackbar
                )
            }
        }
    }
}

@Composable
private fun StudioModelSelectorChip(
    selectedModel: ModelSpec,
    isBn: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MatrixTheme.colors.surfaceElevated,
        border = BorderStroke(0.5.dp, MatrixTheme.colors.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = selectedModel.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MatrixTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${selectedModel.customProviderLabel ?: selectedModel.providerType.displayName} • ${selectedModel.rawModelId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    PricingBadge(tier = selectedModel.pricingTier, isBn = isBn)
                }
            }
            Icon(Icons.Outlined.Tune, contentDescription = "Pick model", tint = MatrixTheme.colors.accent)
        }
    }
}

@Composable
private fun ImageStudioContent(
    state: StudiosUiState,
    isBn: Boolean,
    onEvent: (StudiosEvent) -> Unit,
    onSaveImage: (android.graphics.Bitmap) -> Unit
) {
    val styles = listOf("Photorealistic", "Cyberpunk", "Minimalist 3D", "Watercolor", "Anime")
    val ratios = listOf("1:1", "16:9", "9:16", "4:3", "3:4")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Image, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI ইমেজ স্টুডিও (Nano Banana 2.1)" else "AI Image Studio (Nano Banana 2.1)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.imagePrompt,
                onValueChange = { onEvent(StudiosEvent.UpdateImagePrompt(it)) },
                label = { Text(if (isBn) "ছবির বর্ণনা লিখুন" else "Describe the image") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_prompt_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isBn) "স্টাইল নির্বাচন" else "Style",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.textSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(styles, key = { it }) { style ->
                    FilterChip(
                        selected = state.imageStyle == style,
                        onClick = { onEvent(StudiosEvent.SelectImageStyle(style)) },
                        label = { Text(style) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isBn) "অনুপাত (Aspect Ratio)" else "Aspect Ratio",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.textSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ratios, key = { it }) { ratio ->
                    FilterChip(
                        selected = state.imageAspectRatio == ratio,
                        onClick = { onEvent(StudiosEvent.SelectImageAspectRatio(ratio)) },
                        label = { Text(ratio) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            MatrixActionButton(
                text = if (isBn) "ছবি তৈরি করুন" else "Generate Image",
                icon = Icons.Outlined.AutoAwesome,
                enabled = state.imagePrompt.isNotBlank() && state.imageState !is UiState.Loading,
                onClick = { onEvent(StudiosEvent.GenerateImage) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_image_btn")
            )
        }

        when (val imgState = state.imageState) {
            is UiState.Loading -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = MatrixTheme.colors.accent)
                        Text(
                            text = if (isBn) "Nano Banana 2.1 ছবি তৈরি করছে (৩০-৬০ সেকেন্ড লাগতে পারে)..." else "Synthesizing image (30-60s)...",
                            color = MatrixTheme.colors.textSecondary
                        )
                    }
                }
            }
            is UiState.Success -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = imgState.data.asImageBitmap(),
                        contentDescription = "Generated AI image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MatrixActionButton(
                        text = if (isBn) "গ্যালারিতে সেভ করুন" else "Save to Gallery",
                        icon = Icons.Outlined.Download,
                        onClick = { onSaveImage(imgState.data) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_image_btn")
                    )
                }
            }
            is UiState.Error -> {
                ErrorStateCard(
                    title = if (isBn) "ইমেজ তৈরি হয়নি" else "Image Generation Error",
                    message = imgState.message,
                    retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                    onRetry = { onEvent(StudiosEvent.GenerateImage) }
                )
            }
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun VideoStudioContent(
    state: StudiosUiState,
    isBn: Boolean,
    onEvent: (StudiosEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val durations = listOf(5, 10, 15)
    val ratios = listOf("16:9", "9:16", "1:1")
    var showModelPicker by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Videocam, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI ভিডিও স্টোরিবোর্ড স্টুডিও" else "AI Video Storyboard Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            MatrixBadge(
                text = if (isBn) {
                    "লাইভ: AI স্ক্রিপ্ট ও কী-ফ্রেম • MP4 রেন্ডারিংয়ের জন্য কাস্টম API প্রয়োজন"
                } else {
                    "Live: AI Storyboard & Keyframe • Direct MP4 requires custom video API"
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            StudioModelSelectorChip(
                selectedModel = state.selectedVideoModel,
                isBn = isBn,
                onClick = { showModelPicker = true }
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = state.videoPrompt,
                onValueChange = { onEvent(StudiosEvent.UpdateVideoPrompt(it)) },
                label = { Text(if (isBn) "ভিডিও কনসেপ্ট বা দৃশ্যের বিবরণ" else "Video concept or scene prompt") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_prompt_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                durations.forEach { sec ->
                    FilterChip(
                        selected = state.videoDurationSec == sec,
                        onClick = { onEvent(StudiosEvent.SelectVideoDuration(sec)) },
                        label = { Text("${sec}s") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ratios.forEach { ratio ->
                    FilterChip(
                        selected = state.videoAspectRatio == ratio,
                        onClick = { onEvent(StudiosEvent.SelectVideoAspectRatio(ratio)) },
                        label = { Text(ratio) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            MatrixActionButton(
                text = if (isBn) "স্টোরিবোর্ড ও কী-ফ্রেম তৈরি করুন" else "Generate Storyboard & Keyframe",
                icon = Icons.Outlined.AutoAwesome,
                enabled = state.videoPrompt.isNotBlank() && state.videoScriptState !is UiState.Loading,
                onClick = { onEvent(StudiosEvent.GenerateVideoStoryboard) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("generate_video_btn")
            )
        }

        state.videoKeyframe?.let { bmp ->
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                MatrixBadge(text = if (isBn) "কী-ফ্রেম প্রিভিউ" else "Keyframe Preview")
                Spacer(modifier = Modifier.height(8.dp))
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Video keyframe preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }

        when (val scriptState = state.videoScriptState) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Success -> {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    MarkdownCodeText(
                        markdown = scriptState.data,
                        isBn = isBn,
                        onCopyCode = { onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied") }
                    )
                }
            }
            is UiState.Error -> ErrorStateCard(
                title = if (isBn) "ভিডিও স্টোরিবোর্ড ব্যর্থ" else "Storyboard Error",
                message = scriptState.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(StudiosEvent.GenerateVideoStoryboard) }
            )
            UiState.Idle -> Unit
        }
    }

    if (showModelPicker) {
        SearchableModelPickerSheet(
            models = state.allModels.filter { !it.supportsImageGen },
            selectedModelId = state.videoModelId,
            isBn = isBn,
            onSelectModel = { spec -> onEvent(StudiosEvent.SelectVideoModel(spec.id)) },
            onDismiss = { showModelPicker = false }
        )
    }
}

@Composable
private fun VoiceStudioContent(
    state: StudiosUiState,
    isBn: Boolean,
    onEvent: (StudiosEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    var isSpeaking by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }

    val tts = remember(context) {
        lateinit var instance: TextToSpeech
        instance = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                instance.language = Locale.forLanguageTag("bn-BD")
            }
        }
        instance.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                if (utteranceId == "aimatrix_tts") isSpeaking = false
                if (utteranceId == "aimatrix_wav_export") {
                    val file = File(File(context.cacheDir, "exports"), "aimatrix_voice.wav")
                    if (file.exists() && file.length() > 0) {
                        try {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "audio/wav"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Audio").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val startSpeechRecognition: () -> Unit = {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onShowSnackbar(if (isBn) "ডিভাইসে স্পিচ রিকগনিশন পাওয়া যায়নি" else "Speech recognition unavailable")
        } else {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { isListening = true }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                    isListening = false
                    recognizer.destroy()
                    onShowSnackbar(if (isBn) "ভয়েস রেকর্ড ত্রুটি ($error)" else "Speech error ($error)")
                }
                override fun onResults(results: Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val heard = matches?.firstOrNull().orEmpty()
                    if (heard.isNotBlank()) {
                        val merged = if (state.voiceText.isBlank()) heard else "${state.voiceText} $heard"
                        onEvent(StudiosEvent.UpdateVoiceText(merged))
                    }
                    recognizer.destroy()
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, state.voiceLanguageCode)
            }
            recognizer.startListening(intent)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startSpeechRecognition()
        } else {
            onShowSnackbar(
                if (isBn) "ভয়েস ইনপুটের জন্য মাইক্রোফোন অনুমতি প্রয়োজন" else "Microphone permission required for voice input"
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI ভয়েস স্টুডিও (TTS ও STT)" else "AI Voice Studio (TTS & STT)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            StudioModelSelectorChip(
                selectedModel = state.selectedVoiceModel,
                isBn = isBn,
                onClick = { showModelPicker = true }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.voiceLanguageCode == "bn-BD",
                    onClick = { onEvent(StudiosEvent.SelectVoiceLanguage("bn-BD")) },
                    label = { Text("বাংলা (bn-BD)") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = state.voiceLanguageCode == "en-US",
                    onClick = { onEvent(StudiosEvent.SelectVoiceLanguage("en-US")) },
                    label = { Text("English (en-US)") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.voiceText,
                onValueChange = { onEvent(StudiosEvent.UpdateVoiceText(it)) },
                label = { Text(if (isBn) "ভয়েস স্ক্রিপ্ট বা কথা লিখুন" else "Voice script or dictation") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_text_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${if (isBn) "বলার গতি" else "Speech rate"}: ${String.format(Locale.US, "%.1fx", state.voiceSpeechRate)}",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.textSecondary
            )
            Slider(
                value = state.voiceSpeechRate,
                onValueChange = { onEvent(StudiosEvent.UpdateVoiceRate(it)) },
                valueRange = 0.6f..1.6f
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatrixActionButton(
                    text = if (isSpeaking) (if (isBn) "থামান" else "Stop") else (if (isBn) "শুনুন (TTS)" else "Speak (TTS)"),
                    icon = if (isSpeaking) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                    enabled = state.voiceText.isNotBlank(),
                    onClick = {
                        if (isSpeaking) {
                            tts.stop()
                            isSpeaking = false
                        } else {
                            tts.language = Locale.forLanguageTag(state.voiceLanguageCode)
                            tts.setSpeechRate(state.voiceSpeechRate)
                            tts.speak(state.voiceText, TextToSpeech.QUEUE_FLUSH, null, "aimatrix_tts")
                            isSpeaking = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            startSpeechRecognition()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("voice_mic_btn")
                ) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isListening) (if (isBn) "শুনছি..." else "Listening...") else (if (isBn) "কথা বলুন (STT)" else "Dictate (STT)"))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onEvent(StudiosEvent.PolishVoiceScript(translateToEnglish = false)) },
                    enabled = state.voiceText.isNotBlank() && state.voiceAiState !is UiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (isBn) "বাংলা পরিমার্জন" else "Polish Bangla")
                }
                OutlinedButton(
                    onClick = { onEvent(StudiosEvent.PolishVoiceScript(translateToEnglish = true)) },
                    enabled = state.voiceText.isNotBlank() && state.voiceAiState !is UiState.Loading,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (isBn) "English অনুবাদ" else "Translate EN")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val outFile = File(dir, "aimatrix_voice.wav")
                    tts.language = Locale.forLanguageTag(state.voiceLanguageCode)
                    tts.setSpeechRate(state.voiceSpeechRate)
                    val res = tts.synthesizeToFile(state.voiceText, Bundle(), outFile, "aimatrix_wav_export")
                    if (res == TextToSpeech.SUCCESS) {
                        onShowSnackbar(if (isBn) "অডিও WAV তৈরি হচ্ছে..." else "Synthesizing WAV audio...")
                    } else {
                        onShowSnackbar(if (isBn) "অডিও এক্সপোর্ট ব্যর্থ" else "Audio synthesis failed")
                    }
                },
                enabled = state.voiceText.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(6.dp))
                Text(if (isBn) "অডিও WAV এক্সপোর্ট করুন" else "Export Speech Audio (WAV)")
            }
        }

        if (state.voiceAiState is UiState.Loading) {
            SkeletonLoaderCard(lines = 2)
        } else if (state.voiceAiState is UiState.Error) {
            ErrorStateCard(
                title = "Voice AI Error",
                message = state.voiceAiState.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(StudiosEvent.PolishVoiceScript(false)) }
            )
        }
    }

    if (showModelPicker) {
        SearchableModelPickerSheet(
            models = state.allModels.filter { !it.supportsImageGen },
            selectedModelId = state.voiceModelId,
            isBn = isBn,
            onSelectModel = { spec -> onEvent(StudiosEvent.SelectVoiceModel(spec.id)) },
            onDismiss = { showModelPicker = false }
        )
    }
}

@Preview(name = "Studios Dark")
@Composable
private fun StudiosDarkPreview() {
    AiMatrixTheme(themeMode = ThemeMode.DARK) {
        StudiosScreen(
            state = StudiosUiState(),
            onEvent = {},
            onSaveImage = {},
            onShowSnackbar = {}
        )
    }
}

@Preview(name = "Studios Light")
@Composable
private fun StudiosLightPreview() {
    AiMatrixTheme(themeMode = ThemeMode.LIGHT) {
        StudiosScreen(
            state = StudiosUiState(),
            onEvent = {},
            onSaveImage = {},
            onShowSnackbar = {}
        )
    }
}
