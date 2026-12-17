package com.example.ui.tools

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.domain.model.AiProviderType
import com.example.domain.model.AppLanguage
import com.example.domain.model.ModelSpec
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserCustomProvider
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

@Composable
fun ToolsRoute(
    viewModel: ToolsViewModel,
    initialTab: ToolTab? = null,
    onSelectModelForChat: (String) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab) {
        if (initialTab != null) {
            viewModel.onEvent(ToolsEvent.SelectTab(initialTab))
        }
    }

    ToolsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onSelectModelForChat = onSelectModelForChat,
        onShowSnackbar = onShowSnackbar
    )
}

@Composable
fun ToolsScreen(
    state: ToolsUiState,
    onEvent: (ToolsEvent) -> Unit,
    onSelectModelForChat: (String) -> Unit,
    onShowSnackbar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = state.preferences.language == AppLanguage.BANGLA
    var showProviderDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<UserCustomProvider?>(null) }
    var pickerTargetTab by remember { mutableStateOf<ToolTab?>(null) }

    val tabs = remember(isBn) {
        listOf(
            Triple(ToolTab.WRITING, if (isBn) "রাইটিং" else "Writing", Icons.Outlined.EditNote),
            Triple(ToolTab.CODING, if (isBn) "কোডিং" else "Coding", Icons.Outlined.Code),
            Triple(ToolTab.RESEARCH, if (isBn) "রিসার্চ" else "Research", Icons.Outlined.Science),
            Triple(ToolTab.DOCUMENT, if (isBn) "ডকুমেন্ট" else "Document", Icons.Outlined.Description),
            Triple(ToolTab.EXPLORER, if (isBn) "মডেল ও API" else "Models & APIs", Icons.Outlined.Explore)
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixTheme.colors.background),
        contentPadding = PaddingValues(MatrixTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(MatrixTheme.spacing.md)
    ) {
        item(key = "tools_tabs") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tabs, key = { it.first.name }) { (tab, label, icon) ->
                    FilterChip(
                        selected = state.activeTab == tab,
                        onClick = { onEvent(ToolsEvent.SelectTab(tab)) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tool_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        when (state.activeTab) {
            ToolTab.WRITING -> item(key = "writing_tab") {
                WritingAssistantContent(
                    state = state,
                    isBn = isBn,
                    onOpenModelPicker = { pickerTargetTab = ToolTab.WRITING },
                    onEvent = onEvent,
                    onShowSnackbar = onShowSnackbar
                )
            }
            ToolTab.CODING -> item(key = "coding_tab") {
                CodingAssistantContent(
                    state = state,
                    isBn = isBn,
                    onOpenModelPicker = { pickerTargetTab = ToolTab.CODING },
                    onEvent = onEvent,
                    onShowSnackbar = onShowSnackbar
                )
            }
            ToolTab.RESEARCH -> item(key = "research_tab") {
                ResearchAssistantContent(
                    state = state,
                    isBn = isBn,
                    onOpenModelPicker = { pickerTargetTab = ToolTab.RESEARCH },
                    onEvent = onEvent,
                    onShowSnackbar = onShowSnackbar
                )
            }
            ToolTab.DOCUMENT -> item(key = "document_tab") {
                DocumentAnalyzerContent(
                    state = state,
                    isBn = isBn,
                    onOpenModelPicker = { pickerTargetTab = ToolTab.DOCUMENT },
                    onEvent = onEvent,
                    onShowSnackbar = onShowSnackbar
                )
            }
            ToolTab.EXPLORER -> item(key = "explorer_tab") {
                ModelExplorerContent(
                    state = state,
                    isBn = isBn,
                    onEvent = onEvent,
                    onSelectModelForChat = onSelectModelForChat,
                    onOpenAddProvider = {
                        editingProvider = null
                        showProviderDialog = true
                    },
                    onOpenEditProvider = { cfg ->
                        editingProvider = cfg
                        showProviderDialog = true
                    }
                )
            }
        }
    }

    if (showProviderDialog) {
        AddOrEditProviderDialog(
            existing = editingProvider,
            isBn = isBn,
            onDismiss = { showProviderDialog = false },
            onSave = { id, name, type, baseUrl, apiKey, enabled ->
                onEvent(
                    ToolsEvent.SaveAndDetectProvider(
                        id = id,
                        name = name,
                        type = type,
                        baseUrl = baseUrl,
                        apiKey = apiKey,
                        enabled = enabled
                    )
                )
                showProviderDialog = false
                onShowSnackbar(
                    if (isBn) "প্রোভাইডার সংরক্ষিত ও মডেল ডিটেক্ট শুরু হয়েছে"
                    else "Provider saved — detecting models..."
                )
            }
        )
    }

    pickerTargetTab?.let { target ->
        val selectedId = when (target) {
            ToolTab.WRITING -> state.writingModelId
            ToolTab.CODING -> state.codingModelId
            ToolTab.RESEARCH -> state.researchModelId
            ToolTab.DOCUMENT -> state.docModelId
            ToolTab.EXPLORER -> state.writingModelId
        }
        SearchableModelPickerSheet(
            models = state.allModels.filter { !it.supportsImageGen },
            selectedModelId = selectedId,
            isBn = isBn,
            isRefreshing = state.isRefreshingAll,
            onRefreshModels = { onEvent(ToolsEvent.RefreshAllProviders) },
            onSelectModel = { spec ->
                when (target) {
                    ToolTab.WRITING -> onEvent(ToolsEvent.SelectWritingModel(spec.id))
                    ToolTab.CODING -> onEvent(ToolsEvent.SelectCodingModel(spec.id))
                    ToolTab.RESEARCH -> onEvent(ToolsEvent.SelectResearchModel(spec.id))
                    ToolTab.DOCUMENT -> onEvent(ToolsEvent.SelectDocModel(spec.id))
                    ToolTab.EXPLORER -> Unit
                }
            },
            onDismiss = { pickerTargetTab = null }
        )
    }
}

@Composable
private fun ToolModelSelectorBar(
    model: ModelSpec,
    isBn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = model.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${model.customProviderLabel ?: model.providerType.displayName} • ${model.rawModelId}",
                style = MaterialTheme.typography.labelSmall,
                color = MatrixTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        PricingBadge(tier = model.pricingTier, isBn = isBn)
        Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Select model")
    }
}

@Composable
private fun WritingAssistantContent(
    state: ToolsUiState,
    isBn: Boolean,
    onOpenModelPicker: () -> Unit,
    onEvent: (ToolsEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val formats = listOf("Article / Blog", "Email", "Social Post", "Essay / Summary", "Bangla Creative")
    val tones = listOf("Professional", "Friendly", "Academic", "Persuasive")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI রাইটিং সহকারী" else "AI Writing Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ToolModelSelectorBar(
                model = state.modelById(state.writingModelId),
                isBn = isBn,
                onClick = onOpenModelPicker,
                modifier = Modifier.testTag("writing_model_selector")
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(formats, key = { it }) { fmt ->
                    FilterChip(
                        selected = state.writingFormat == fmt,
                        onClick = { onEvent(ToolsEvent.SelectWritingFormat(fmt)) },
                        label = { Text(fmt) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tones, key = { it }) { tone ->
                    FilterChip(
                        selected = state.writingTone == tone,
                        onClick = { onEvent(ToolsEvent.SelectWritingTone(tone)) },
                        label = { Text(tone) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.writingPrompt,
                onValueChange = { onEvent(ToolsEvent.UpdateWritingPrompt(it)) },
                label = { Text(if (isBn) "বিষয় বা খসড়া লিখুন" else "Topic, outline, or draft to refine") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("writing_prompt_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            MatrixActionButton(
                text = if (isBn) "লেখা তৈরি করুন" else "Generate Writing",
                icon = Icons.Outlined.EditNote,
                enabled = state.writingPrompt.isNotBlank() && state.writingResult !is UiState.Loading,
                onClick = { onEvent(ToolsEvent.RunWritingAssistant) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_writing_btn")
            )
        }

        when (val res = state.writingResult) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Success -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixBadge(text = "${state.writingFormat} • ${state.writingTone}")
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(res.data))
                        onShowSnackbar(if (isBn) "লেখা কপি হয়েছে" else "Writing copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy text")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                MarkdownCodeText(
                    markdown = res.data,
                    isBn = isBn,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(it))
                        onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied")
                    }
                )
            }
            is UiState.Error -> ErrorStateCard(
                title = "Writing Error",
                message = res.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(ToolsEvent.RunWritingAssistant) }
            )
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun CodingAssistantContent(
    state: ToolsUiState,
    isBn: Boolean,
    onOpenModelPicker: () -> Unit,
    onEvent: (ToolsEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val languages = listOf("Kotlin", "Python", "TypeScript", "Dart", "SQL", "C++")
    val tasks = listOf("Generate", "Explain", "Debug", "Optimize")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Code, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI কোডিং সহকারী" else "AI Coding Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ToolModelSelectorBar(
                model = state.modelById(state.codingModelId),
                isBn = isBn,
                onClick = onOpenModelPicker,
                modifier = Modifier.testTag("coding_model_selector")
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(languages, key = { it }) { lang ->
                    FilterChip(
                        selected = state.codingLanguage == lang,
                        onClick = { onEvent(ToolsEvent.SelectCodingLanguage(lang)) },
                        label = { Text(lang) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasks, key = { it }) { task ->
                    FilterChip(
                        selected = state.codingTask == task,
                        onClick = { onEvent(ToolsEvent.SelectCodingTask(task)) },
                        label = { Text(task) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Outlined.Psychology, contentDescription = null, tint = MatrixTheme.colors.primary)
                    Text(
                        text = if (isBn) "High Thinking মোড" else "High Thinking Mode",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textPrimary
                    )
                }
                Switch(
                    checked = state.codingHighThinking,
                    onCheckedChange = { onEvent(ToolsEvent.ToggleCodingHighThinking(it)) }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.codingPrompt,
                onValueChange = { onEvent(ToolsEvent.UpdateCodingPrompt(it)) },
                label = { Text(if (isBn) "কোড বা সমস্যা লিখুন" else "Describe code or paste snippet") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("coding_prompt_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            MatrixActionButton(
                text = if (isBn) "কোড বিশ্লেষণ / তৈরি করুন" else "Run Coding Assistant",
                icon = Icons.Outlined.Code,
                enabled = state.codingPrompt.isNotBlank() && state.codingResult !is UiState.Loading,
                onClick = { onEvent(ToolsEvent.RunCodingAssistant) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_coding_btn")
            )
        }

        when (val res = state.codingResult) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Success -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixBadge(text = "${state.codingLanguage} • ${state.codingTask}")
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(res.data))
                        onShowSnackbar(if (isBn) "কোড কপি হয়েছে" else "Code copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy code")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                MarkdownCodeText(
                    markdown = res.data,
                    isBn = isBn,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(it))
                        onShowSnackbar(if (isBn) "কোড কপি হয়েছে" else "Code copied")
                    }
                )
            }
            is UiState.Error -> ErrorStateCard(
                title = "Coding Error",
                message = res.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(ToolsEvent.RunCodingAssistant) }
            )
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun ResearchAssistantContent(
    state: ToolsUiState,
    isBn: Boolean,
    onOpenModelPicker: () -> Unit,
    onEvent: (ToolsEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val modes = listOf("Topic Analysis", "Literature Review", "Research Plan", "Executive Report")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Science, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "AI রিসার্চ সহকারী" else "AI Research Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ToolModelSelectorBar(
                model = state.modelById(state.researchModelId),
                isBn = isBn,
                onClick = onOpenModelPicker,
                modifier = Modifier.testTag("research_model_selector")
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(modes, key = { it }) { mode ->
                    FilterChip(
                        selected = state.researchMode == mode,
                        onClick = { onEvent(ToolsEvent.SelectResearchMode(mode)) },
                        label = { Text(mode) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBn) "গভীর বিশ্লেষণ (High Thinking)" else "Deep Reasoning (High Thinking)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MatrixTheme.colors.textPrimary
                )
                Switch(
                    checked = state.researchHighThinking,
                    onCheckedChange = { onEvent(ToolsEvent.ToggleResearchHighThinking(it)) }
                )
            }
            OutlinedTextField(
                value = state.researchTopic,
                onValueChange = { onEvent(ToolsEvent.UpdateResearchTopic(it)) },
                label = { Text(if (isBn) "গবেষণার বিষয় লিখুন" else "Enter research topic") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("research_topic_input")
            )
            Spacer(modifier = Modifier.height(12.dp))
            MatrixActionButton(
                text = if (isBn) "গবেষণা প্রতিবেদন তৈরি করুন" else "Generate Research Brief",
                icon = Icons.Outlined.Science,
                enabled = state.researchTopic.isNotBlank() && state.researchResult !is UiState.Loading,
                onClick = { onEvent(ToolsEvent.RunResearchAssistant) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("run_research_btn")
            )
        }

        when (val res = state.researchResult) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Success -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixBadge(text = state.researchMode)
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(res.data))
                        onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy research")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                MarkdownCodeText(
                    markdown = res.data,
                    isBn = isBn,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(it))
                        onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied")
                    }
                )
            }
            is UiState.Error -> ErrorStateCard(
                title = "Research Error",
                message = res.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(ToolsEvent.RunResearchAssistant) }
            )
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun DocumentAnalyzerContent(
    state: ToolsUiState,
    isBn: Boolean,
    onOpenModelPicker: () -> Unit,
    onEvent: (ToolsEvent) -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
            if (mime.contains("pdf", ignoreCase = true) || name.endsWith(".pdf", true)) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null && bytes.size <= 15 * 1024 * 1024) {
                    onEvent(ToolsEvent.SetDocumentPdf(name, bytes))
                }
            } else {
                val txt = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader().readText().take(20_000)
                }.orEmpty()
                onEvent(ToolsEvent.SetDocumentText(name, txt))
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = try {
                val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = false
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }
                val ratio = minOf(1024f / raw.width, 1024f / raw.height, 1f)
                if (ratio < 1f) {
                    Bitmap.createScaledBitmap(raw, (raw.width * ratio).toInt(), (raw.height * ratio).toInt(), true)
                } else raw
            } catch (_: Exception) { null }
            if (bmp != null) {
                onEvent(ToolsEvent.SetDocumentImage("document_image.jpg", bmp))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "ডকুমেন্ট বিশ্লেষক (PDF / TXT / Image)" else "Document Analyzer (PDF / TXT / Image)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            ToolModelSelectorBar(
                model = state.modelById(state.docModelId),
                isBn = isBn,
                onClick = onOpenModelPicker,
                modifier = Modifier.testTag("doc_model_selector")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { docPicker.launch(arrayOf("application/pdf", "text/plain", "*/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isBn) "PDF / TXT নিন" else "Pick PDF/TXT")
                }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isBn) "ছবি স্ক্যান" else "Pick Image")
                }
            }
            if (state.docName != null) {
                Spacer(modifier = Modifier.height(8.dp))
                MatrixBadge(text = state.docName)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.docQuestion,
                onValueChange = { onEvent(ToolsEvent.UpdateDocQuestion(it)) },
                label = { Text(if (isBn) "ডকুমেন্ট সম্পর্কে প্রশ্ন লিখুন" else "Ask a question about this document") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onEvent(ToolsEvent.RunDocumentAnalysis(if (isBn) "এই ডকুমেন্টের মূল সারাংশ ও পয়েন্টগুলো বাংলায় লিখো।" else "Summarize this document with key takeaways."))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (isBn) "সারাংশ" else "Summarize")
                }
                MatrixActionButton(
                    text = if (isBn) "বিশ্লেষণ করুন" else "Analyze",
                    onClick = { onEvent(ToolsEvent.RunDocumentAnalysis(null)) },
                    enabled = state.docResult !is UiState.Loading,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        when (val res = state.docResult) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Success -> GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MatrixBadge(text = state.docName ?: (if (isBn) "ফলাফল" else "Analysis"))
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(res.data))
                        onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy analysis")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                MarkdownCodeText(
                    markdown = res.data,
                    isBn = isBn,
                    onCopyCode = {
                        clipboard.setText(AnnotatedString(it))
                        onShowSnackbar(if (isBn) "কপি হয়েছে" else "Copied")
                    }
                )
            }
            is UiState.Error -> ErrorStateCard(
                title = "Document Error",
                message = res.message,
                retryLabel = if (isBn) "আবার চেষ্টা করুন" else "Retry",
                onRetry = { onEvent(ToolsEvent.RunDocumentAnalysis(null)) }
            )
            UiState.Idle -> Unit
        }
    }
}

@Composable
private fun ModelExplorerContent(
    state: ToolsUiState,
    isBn: Boolean,
    onEvent: (ToolsEvent) -> Unit,
    onSelectModelForChat: (String) -> Unit,
    onOpenAddProvider: () -> Unit,
    onOpenEditProvider: (UserCustomProvider) -> Unit
) {
    val filteredModels = remember(state.allModels, state.selectedProviderFilter, state.explorerQuery) {
        state.allModels.filter { spec ->
            val matchesProvider = state.selectedProviderFilter == null || spec.providerType == state.selectedProviderFilter
            val matchesQuery = state.explorerQuery.isBlank() ||
                spec.displayName.contains(state.explorerQuery, ignoreCase = true) ||
                spec.rawModelId.contains(state.explorerQuery, ignoreCase = true) ||
                spec.providerType.displayName.contains(state.explorerQuery, ignoreCase = true) ||
                (spec.customProviderLabel?.contains(state.explorerQuery, ignoreCase = true) == true)
            matchesProvider && matchesQuery
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!state.providerSyncStatusMessage.isNullOrBlank()) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = MatrixTheme.colors.accent
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.providerSyncStatusMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onEvent(ToolsEvent.ClearProviderStatusMessage) }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Dismiss status")
                    }
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Explore, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "অটো মডেল ডিটেকশন ও API প্রোভাইডার" else "Auto Model Detection & Providers",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = state.explorerQuery,
                onValueChange = { onEvent(ToolsEvent.UpdateExplorerQuery(it)) },
                label = { Text(if (isBn) "মডেল আইডি বা প্রোভাইডার খুঁজুন" else "Search model ID or provider") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = state.selectedProviderFilter == null,
                        onClick = { onEvent(ToolsEvent.FilterProvider(null)) },
                        label = { Text(if (isBn) "সব (${state.allModels.size})" else "All (${state.allModels.size})") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
                items(AiProviderType.entries, key = { it.name }) { provider ->
                    FilterChip(
                        selected = state.selectedProviderFilter == provider,
                        onClick = { onEvent(ToolsEvent.FilterProvider(provider)) },
                        label = { Text(provider.displayName) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatrixActionButton(
                    text = if (isBn) "API প্রোভাইডার যোগ" else "Add Provider",
                    icon = Icons.Outlined.Add,
                    onClick = onOpenAddProvider,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_custom_api_btn")
                )
                OutlinedButton(
                    onClick = { onEvent(ToolsEvent.RefreshAllProviders) },
                    enabled = !state.isRefreshingAll && state.customProviders.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("refresh_all_providers_btn")
                ) {
                    if (state.isRefreshingAll) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (isBn) "সব রিফ্রেশ" else "Refresh All")
                }
            }
        }

        if (state.customProviders.isNotEmpty()) {
            Text(
                text = if (isBn) "সংরক্ষিত API প্রোভাইডার (${state.customProviders.size})" else "Configured API Providers (${state.customProviders.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MatrixTheme.colors.textPrimary
            )
            state.customProviders.forEach { cfg ->
                SavedProviderCard(
                    provider = cfg,
                    isBusy = cfg.id in state.busyProviderIds,
                    isBn = isBn,
                    onToggleEnabled = { onEvent(ToolsEvent.ToggleCustomProvider(cfg)) },
                    onSelectModel = { modelId -> onEvent(ToolsEvent.SelectProviderModel(cfg.id, modelId)) },
                    onRefreshModels = { onEvent(ToolsEvent.RefreshProviderModels(cfg.id)) },
                    onEdit = { onOpenEditProvider(cfg) },
                    onDelete = { onEvent(ToolsEvent.DeleteCustomProvider(cfg.id)) }
                )
            }
        }

        Text(
            text = if (isBn) "উপলব্ধ মডেল ক্যাটালগ (${filteredModels.size})" else "Available Model Catalog (${filteredModels.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MatrixTheme.colors.textPrimary
        )

        filteredModels.forEach { model ->
            val isFav = model.id in state.preferences.favoriteModelIds
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (!model.supportsImageGen) onSelectModelForChat(model.id) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = model.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixTheme.colors.textPrimary
                        )
                        Text(
                            text = "${model.customProviderLabel ?: model.providerType.displayName} • ${model.rawModelId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MatrixTheme.colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isBn) model.descriptionBn else model.descriptionEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MatrixTheme.colors.textSecondary
                        )
                    }
                    IconButton(onClick = { onEvent(ToolsEvent.ToggleFavoriteModel(model.id)) }) {
                        Icon(
                            imageVector = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Toggle favorite",
                            tint = if (isFav) MatrixTheme.colors.accent else MatrixTheme.colors.textSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MatrixBadge(text = model.providerType.displayName)
                    PricingBadge(tier = model.pricingTier, isBn = isBn)
                }
            }
        }
    }
}

@Preview(name = "Tools Dark")
@Composable
private fun ToolsDarkPreview() {
    AiMatrixTheme(themeMode = ThemeMode.DARK) {
        ToolsScreen(
            state = ToolsUiState(),
            onEvent = {},
            onSelectModelForChat = {},
            onShowSnackbar = {}
        )
    }
}

@Preview(name = "Tools Light")
@Composable
private fun ToolsLightPreview() {
    AiMatrixTheme(themeMode = ThemeMode.LIGHT) {
        ToolsScreen(
            state = ToolsUiState(),
            onEvent = {},
            onSelectModelForChat = {},
            onShowSnackbar = {}
        )
    }
}
