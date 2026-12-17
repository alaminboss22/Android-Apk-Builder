package com.example.ui.chat

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ThinkingMode
import com.example.domain.model.ThinkingSupportResult
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme

enum class PlusMenuOption {
    UPLOAD_IMAGE,
    UPLOAD_FILE,
    CAMERA,
    WEB_SEARCH,
    CREATE_IMAGE,
    CREATE_VIDEO,
    CODING,
    VOICE
}

@Composable
fun VoiceConversationStatusBanner(
    voiceStage: VoiceChatStage,
    isDictating: Boolean,
    isBn: Boolean,
    onStopSpeakingOrListening: () -> Unit,
    onDismissVoiceMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = voiceStage != VoiceChatStage.IDLE || isDictating
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(MatrixTheme.motion.effectiveDurationMs)),
        exit = fadeOut(tween(MatrixTheme.motion.effectiveDurationMs)),
        modifier = modifier
    ) {
        val statusLabel = when {
            isDictating -> if (isBn) "ভয়েস ডিক্টেশন চলছে — কথা বলুন..." else "Listening for dictation..."
            voiceStage == VoiceChatStage.LISTENING ->
                if (isBn) "ভয়েস চ্যাট শুনছে — প্রশ্ন বলুন..." else "Voice Chat listening — speak now..."
            voiceStage == VoiceChatStage.PROCESSING ->
                if (isBn) "AI উত্তর তৈরি করছে..." else "Processing voice request..."
            voiceStage == VoiceChatStage.SPEAKING ->
                if (isBn) "AI উত্তর পড়ে শোনাচ্ছে..." else "Speaking AI response..."
            else -> ""
        }
        Surface(
            color = MatrixTheme.colors.capsuleSurface,
            border = BorderStroke(0.5.dp, MatrixTheme.colors.accent.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = MatrixTheme.colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MatrixTheme.colors.capsuleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onStopSpeakingOrListening,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeOff,
                        contentDescription = null,
                        tint = MatrixTheme.colors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isBn) "থামান" else "Stop",
                        color = MatrixTheme.colors.accent
                    )
                }
                IconButton(onClick = onDismissVoiceMode) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Exit voice mode",
                        tint = MatrixTheme.colors.capsulePlaceholder
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentPreviewBar(
    attachedImage: Bitmap?,
    attachedDocName: String?,
    isWebSearchEnabled: Boolean,
    isBn: Boolean,
    onRemoveImage: () -> Unit,
    onRemoveDoc: () -> Unit,
    onDisableWebSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (attachedImage == null && attachedDocName == null && !isWebSearchEnabled) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MatrixTheme.colors.capsuleBg)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (attachedImage != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MatrixTheme.colors.capsuleSurface,
                border = BorderStroke(0.5.dp, MatrixTheme.colors.border)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Image(
                        bitmap = attachedImage.asImageBitmap(),
                        contentDescription = "Attached image preview",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    IconButton(onClick = onRemoveImage) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove attached image",
                            tint = MatrixTheme.colors.capsuleText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (attachedDocName != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MatrixTheme.colors.capsuleSurface,
                border = BorderStroke(0.5.dp, MatrixTheme.colors.border)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp)
                ) {
                    Text(
                        text = attachedDocName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MatrixTheme.colors.capsuleText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onRemoveDoc) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Remove attached document",
                            tint = MatrixTheme.colors.capsuleText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (isWebSearchEnabled) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MatrixTheme.colors.capsuleSurface,
                border = BorderStroke(0.5.dp, MatrixTheme.colors.accent)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp)
                ) {
                    MatrixBadge(text = if (isBn) "ওয়েব সার্চ" else "Web Search")
                    IconButton(onClick = onDisableWebSearch) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Disable web search",
                            tint = MatrixTheme.colors.capsuleText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThinkingModeSelectorBar(
    selectedMode: ThinkingMode,
    thinkingSupport: ThinkingSupportResult,
    isBn: Boolean,
    onSelectMode: (ThinkingMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val modeLabel = if (isBn) selectedMode.labelBn else selectedMode.labelEn
    val prefixLabel = if (isBn) "থিংকিং:" else "Thinking:"
    val showFallbackHint = !thinkingSupport.isNativelySupported &&
        (selectedMode == ThinkingMode.THINKING || selectedMode == ThinkingMode.DEEP_THINKING)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MatrixTheme.colors.capsuleBg)
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Surface(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(16.dp),
                    color = if (expanded) MatrixTheme.colors.thinkingPillHover else MatrixTheme.colors.thinkingPillBg,
                    border = BorderStroke(1.dp, MatrixTheme.colors.thinkingPillBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = "$prefixLabel $modeLabel" }
                        .testTag("thinking_mode_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Psychology,
                            contentDescription = null,
                            tint = if (selectedMode == ThinkingMode.THINKING || selectedMode == ThinkingMode.DEEP_THINKING) {
                                MatrixTheme.colors.capsuleText
                            } else {
                                MatrixTheme.colors.capsulePlaceholder
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = prefixLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MatrixTheme.colors.capsulePlaceholder,
                            maxLines = 1
                        )
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MatrixTheme.colors.capsuleText,
                            maxLines = 1
                        )
                        if (showFallbackHint) {
                            Text(
                                text = if (isBn) "• সাধারণ" else "• Std",
                                style = MaterialTheme.typography.labelSmall,
                                color = MatrixTheme.colors.warning,
                                maxLines = 1
                            )
                        }
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Outlined.KeyboardArrowUp
                            } else {
                                Icons.Outlined.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MatrixTheme.colors.capsulePlaceholder,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    containerColor = MatrixTheme.colors.thinkingPillBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MatrixTheme.colors.thinkingPillBorder),
                    modifier = Modifier.testTag("thinking_mode_menu")
                ) {
                    ThinkingMode.entries.forEach { mode ->
                        val isSelected = mode == selectedMode
                        val label = if (isBn) mode.labelBn else mode.labelEn
                        val desc = if (isBn) mode.descBn else mode.descEn
                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                            ),
                                            color = MatrixTheme.colors.capsuleText
                                        )
                                        if (mode.isRecommended) {
                                            Text(
                                                text = if (isBn) "প্রস্তাবিত" else "Default",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MatrixTheme.colors.capsulePlaceholder
                                            )
                                        }
                                    }
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MatrixTheme.colors.capsulePlaceholder,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            trailingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = MatrixTheme.colors.capsuleText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            onClick = {
                                expanded = false
                                onSelectMode(mode)
                            },
                            modifier = Modifier.testTag("thinking_opt_${mode.name.lowercase()}")
                        )
                    }
                    if (!thinkingSupport.isNativelySupported) {
                        HorizontalDivider(color = MatrixTheme.colors.thinkingPillBorder)
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MatrixTheme.colors.warning,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = (if (isBn) thinkingSupport.noteBn else thinkingSupport.noteEn)
                                    ?: if (isBn) "এই মডেল সাধারণ মোডে চলবে" else "Standard mode active for this model",
                                style = MaterialTheme.typography.labelSmall,
                                color = MatrixTheme.colors.capsulePlaceholder
                            )
                        }
                    }
                }
            }

            if (showFallbackHint) {
                val note = (if (isBn) thinkingSupport.noteBn else thinkingSupport.noteEn).orEmpty()
                if (note.isNotBlank()) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixTheme.colors.capsulePlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun PureBlackCapsuleComposer(
    promptInput: String,
    actionMode: ComposerActionMode,
    isVoiceChatActive: Boolean,
    isDictating: Boolean,
    onInputChange: (String) -> Unit,
    onOpenPlusMenu: () -> Unit,
    onVoiceChatClick: () -> Unit,
    onMicDictateClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val voiceInteraction = remember { MutableInteractionSource() }
    val isVoicePressed by voiceInteraction.collectIsPressedAsState()
    val voiceScale by animateFloatAsState(
        targetValue = if (isVoicePressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = MatrixTheme.motion.effectiveDurationMs),
        label = "voiceScale"
    )

    val isGenerating = actionMode == ComposerActionMode.STOP

    // Outer container uses pure black (#000000) background per spec
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MatrixTheme.colors.capsuleBg)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("chat_composer_surface")
    ) {
        // Inner capsule (#202020) with pill corners
        Surface(
            shape = CircleShape,
            color = MatrixTheme.colors.capsuleSurface,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_input_capsule")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. [ + ] Plus Menu Button
                IconButton(
                    onClick = onOpenPlusMenu,
                    modifier = Modifier.testTag("chat_plus_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MatrixTheme.colors.capsuleHover),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = "Open tools and attachments",
                            tint = MatrixTheme.colors.capsuleText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // 2. [ Message Input ]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (promptInput.isEmpty()) {
                        Text(
                            text = if (isGenerating) "AI is generating..." else "Ask anything...",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                            color = MatrixTheme.colors.capsulePlaceholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = promptInput,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MatrixTheme.colors.capsuleText,
                            fontSize = 15.sp
                        ),
                        cursorBrush = SolidColor(MatrixTheme.colors.capsuleText),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (promptInput.isNotBlank() && !isGenerating) {
                                ImeAction.Send
                            } else {
                                ImeAction.Default
                            }
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (actionMode == ComposerActionMode.SEND) onSendClick()
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_prompt_input")
                    )
                }

                // 3. [ Voice Chat Icon ] — ALWAYS immediately LEFT of Dynamic Action Button
                IconButton(
                    onClick = onVoiceChatClick,
                    interactionSource = voiceInteraction,
                    modifier = Modifier
                        .scale(voiceScale)
                        .semantics { contentDescription = "Start voice conversation" }
                        .testTag("voice_chat_button")
                ) {
                    val bgTint = when {
                        isVoiceChatActive -> MatrixTheme.colors.accent.copy(alpha = 0.28f)
                        isVoicePressed -> MatrixTheme.colors.capsuleHover
                        else -> Color.Transparent
                    }
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(bgTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = "Voice Chat",
                            tint = MatrixTheme.colors.capsuleText,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                // 4. [ Dynamic Action Button ]: Microphone / Send Arrow / Stop Square
                when (actionMode) {
                    ComposerActionMode.STOP -> {
                        IconButton(
                            onClick = onStopClick,
                            modifier = Modifier.testTag("chat_stop_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MatrixTheme.colors.capsuleActionBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop AI generation",
                                    tint = MatrixTheme.colors.capsuleActionFg,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    ComposerActionMode.SEND -> {
                        IconButton(
                            onClick = onSendClick,
                            modifier = Modifier.testTag("chat_send_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MatrixTheme.colors.capsuleActionBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = "Send prompt",
                                    tint = MatrixTheme.colors.capsuleActionFg,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }

                    ComposerActionMode.MICROPHONE -> {
                        IconButton(
                            onClick = onMicDictateClick,
                            modifier = Modifier.testTag("chat_mic_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDictating) MatrixTheme.colors.error
                                        else MatrixTheme.colors.capsuleHover
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = if (isDictating) "Stop microphone" else "Voice dictation",
                                    tint = MatrixTheme.colors.capsuleText,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlusMenuBottomSheet(
    isBn: Boolean,
    isWebSearchEnabled: Boolean,
    onSelectOption: (PlusMenuOption) -> Unit,
    onDismiss: () -> Unit
) {
    val items = remember(isBn, isWebSearchEnabled) {
        listOf(
            Triple(PlusMenuOption.UPLOAD_IMAGE, Icons.Outlined.Image, if (isBn) "ছবি আপলোড" else "Upload Image"),
            Triple(PlusMenuOption.UPLOAD_FILE, Icons.Outlined.AttachFile, if (isBn) "ফাইল (PDF, DOCX, TXT)" else "Upload File (PDF, DOCX, TXT)"),
            Triple(PlusMenuOption.CAMERA, Icons.Outlined.CameraAlt, if (isBn) "ক্যামেরা" else "Camera"),
            Triple(
                PlusMenuOption.WEB_SEARCH,
                Icons.Outlined.Public,
                if (isWebSearchEnabled) (if (isBn) "ওয়েব সার্চ (সক্রিয়)" else "Web Search (On)")
                else (if (isBn) "ওয়েব সার্চ" else "Web Search")
            ),
            Triple(PlusMenuOption.CREATE_IMAGE, Icons.Outlined.AutoAwesome, if (isBn) "ছবি তৈরি (Image)" else "Create Image"),
            Triple(PlusMenuOption.CREATE_VIDEO, Icons.Outlined.Videocam, if (isBn) "ভিডিও তৈরি (Video)" else "Create Video"),
            Triple(PlusMenuOption.CODING, Icons.Outlined.Code, if (isBn) "কোডিং সহকারী" else "Coding"),
            Triple(PlusMenuOption.VOICE, Icons.Outlined.GraphicEq, if (isBn) "ভয়েস স্টুডিও" else "Voice")
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MatrixTheme.colors.capsuleSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isBn) "AI টুলস ও অ্যাটাচমেন্ট" else "Tools & Attachments",
                style = MaterialTheme.typography.titleMedium,
                color = MatrixTheme.colors.capsuleText
            )
            items.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (option, icon, label) ->
                        PlusMenuTile(
                            icon = icon,
                            label = label,
                            highlighted = option == PlusMenuOption.WEB_SEARCH && isWebSearchEnabled,
                            onClick = {
                                onDismiss()
                                onSelectOption(option)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("plus_opt_${option.name.lowercase()}")
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PlusMenuTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) MatrixTheme.colors.accent.copy(alpha = 0.2f) else MatrixTheme.colors.capsuleHover,
        border = BorderStroke(
            width = 0.5.dp,
            color = if (highlighted) MatrixTheme.colors.accent else MatrixTheme.colors.border
        ),
        modifier = modifier.heightIn(min = 54.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MatrixTheme.colors.accent else MatrixTheme.colors.capsuleText,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MatrixTheme.colors.capsuleText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
