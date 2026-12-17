package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AiToolCategory
import com.example.domain.model.AppLanguage
import com.example.domain.model.ChatConversationItem
import com.example.domain.model.ModelSpec
import com.example.domain.model.ThemeMode
import com.example.ui.theme.AiMatrixTheme
import com.example.ui.theme.EmptyStateCard
import com.example.ui.theme.GlassCard
import com.example.ui.theme.MatrixActionButton
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme
import com.example.ui.theme.OfflineBanner
import com.example.ui.theme.PricingBadge

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    isSignedIn: Boolean,
    onOpenTool: (AiToolCategory) -> Unit,
    onOpenConversation: (String) -> Unit,
    onSelectModelForChat: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        isSignedIn = isSignedIn,
        onEvent = viewModel::onEvent,
        onOpenTool = onOpenTool,
        onOpenConversation = onOpenConversation,
        onSelectModelForChat = onSelectModelForChat
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    isSignedIn: Boolean,
    onEvent: (HomeEvent) -> Unit,
    onOpenTool: (AiToolCategory) -> Unit,
    onOpenConversation: (String) -> Unit,
    onSelectModelForChat: (String) -> Unit,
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
        if (!state.isOnline) {
            item(key = "offline_banner") {
                OfflineBanner(
                    message = if (isBn) {
                        "অফলাইন মোড: সংরক্ষিত লোকাল চ্যাট দেখতে পারবেন, AI কলের জন্য ইন্টারনেট প্রয়োজন।"
                    } else {
                        "Offline mode: Local chats remain available; cloud AI requires internet."
                    }
                )
            }
        }

        // Skippable first-time onboarding spotlight
        item(key = "onboarding_card") {
            AnimatedVisibility(
                visible = !state.preferences.onboardingCompleted,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MatrixTheme.colors.primary.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MatrixBadge(
                            text = if (isBn) "নতুন ব্যবহারকারী গাইড" else "Quick Guide",
                            color = MatrixTheme.colors.primary
                        )
                        TextButton(
                            onClick = { onEvent(HomeEvent.CompleteOnboarding) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("skip_onboarding_btn")
                        ) {
                            Text(
                                text = if (isBn) "এড়িয়ে যান" else "Skip",
                                color = MatrixTheme.colors.textSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isBn) {
                            "AI MATRIX-এ স্বাগতম — লগইন ছাড়াই শুরু করুন"
                        } else {
                            "Welcome to AI MATRIX — Start without login"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MatrixTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isBn) {
                            "একই প্রম্পট একাধিক মডেলে পাঠান, High Thinking চালু করুন, অথবা নিজস্ব API Key যোগ করে স্বয়ংক্রিয়ভাবে মডেল ডিটেক্ট করুন।"
                        } else {
                            "Compare multiple models side by side, toggle High Thinking, or connect any OpenAI-compatible API key with automatic model detection."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    MatrixActionButton(
                        text = if (isBn) "চ্যাট শুরু করুন" else "Start Chatting",
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = {
                            onEvent(HomeEvent.CompleteOnboarding)
                            onOpenTool(AiToolCategory.CHAT)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_start_btn")
                    )
                }
            }
        }

        // Hero Welcome Glass Banner
        item(key = "hero_banner") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_matrix_1797440427345),
                    contentDescription = stringResource(id = R.string.hero_banner_desc),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0x66090D19),
                                    Color(0xE6090D19)
                                )
                            )
                        )
                        .padding(MatrixTheme.spacing.md)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MatrixBadge(
                                text = if (isSignedIn) {
                                    if (isBn) "ক্লাউড সিঙ্ক সক্রিয়" else "Cloud Synced"
                                } else {
                                    if (isBn) "গেস্ট মোড সক্রিয়" else "Guest Mode Active"
                                },
                                color = MatrixTheme.colors.accent
                            )
                            MatrixBadge(
                                text = "${state.availableModelsCount} ${if (isBn) "মডেল" else "Models"}",
                                color = MatrixTheme.colors.primary
                            )
                        }

                        Column {
                            Text(
                                text = "AI MATRIX",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color(0xFFF8FAFC)
                            )
                            Text(
                                text = if (isBn) {
                                    "One Matrix. Many Possibilities. • বাংলা ও মাল্টি-AI প্ল্যাটফর্ম"
                                } else {
                                    "One Matrix. Many Possibilities. • Unified Multi-AI Hub"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Grid (2 columns in rows)
        item(key = "quick_tools_header") {
            Text(
                text = if (isBn) "দ্রুত AI টুলস" else "Quick AI Tools",
                style = MaterialTheme.typography.titleLarge,
                color = MatrixTheme.colors.textPrimary
            )
        }

        val toolPairs = AiToolCategory.entries.chunked(2)
        items(toolPairs, key = { pair -> pair.joinToString { it.name } }) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { category ->
                    QuickToolCard(
                        category = category,
                        isBn = isBn,
                        onClick = { onOpenTool(category) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Favorite Models Strip
        item(key = "fav_models_header") {
            Text(
                text = if (isBn) "পছন্দের AI মডেল" else "Favorite AI Models",
                style = MaterialTheme.typography.titleLarge,
                color = MatrixTheme.colors.textPrimary
            )
        }

        item(key = "fav_models_row") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.favoriteModels, key = { it.id }) { model ->
                    FavoriteModelCard(
                        model = model,
                        isBn = isBn,
                        onClick = { onSelectModelForChat(model.id) }
                    )
                }
            }
        }

        // Usage & Provider Overview Card
        item(key = "usage_overview") {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isBn) "সিস্টেম, প্রোভাইডার ও ব্যবহার সারাংশ" else "Usage & Provider Overview",
                    style = MaterialTheme.typography.titleMedium,
                    color = MatrixTheme.colors.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetricChip(
                        label = if (isBn) "সক্রিয় প্রোভাইডার" else "Connected APIs",
                        value = state.connectedProvidersCount.toString()
                    )
                    MetricChip(
                        label = if (isBn) "উপলব্ধ মডেল" else "Models",
                        value = state.availableModelsCount.toString()
                    )
                    MetricChip(
                        label = if (isBn) "API রিকোয়েস্ট" else "Requests",
                        value = state.usageStats.totalRequests.toString()
                    )
                    MetricChip(
                        label = if (isBn) "টোকেন" else "Tokens",
                        value = state.usageStats.totalTokens.toString()
                    )
                }
            }
        }

        // Recent Conversations
        item(key = "recent_chats_header") {
            Text(
                text = if (isBn) "সাম্প্রতিক কথোপকথন" else "Recent Conversations",
                style = MaterialTheme.typography.titleLarge,
                color = MatrixTheme.colors.textPrimary
            )
        }

        if (state.conversations.isEmpty()) {
            item(key = "empty_recent_chats") {
                EmptyStateCard(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = if (isBn) "এখনও কোনো চ্যাট সংরক্ষিত নেই" else "No saved conversations yet",
                    subtitle = if (isBn) {
                        "গেস্ট মোডেই AI চ্যাট শুরু করুন — আপনার কথোপকথন ডিভাইসে সুরক্ষিত থাকবে।"
                    } else {
                        "Start chatting in Guest Mode — your history stays safely stored locally."
                    },
                    actionLabel = if (isBn) "নতুন চ্যাট খুলুন" else "Open AI Chat",
                    onAction = { onOpenTool(AiToolCategory.CHAT) }
                )
            }
        } else {
            items(state.conversations.take(8), key = { it.id }) { conv ->
                RecentConversationCard(
                    conversation = conv,
                    onClick = { onOpenConversation(conv.id) },
                    onDelete = { onEvent(HomeEvent.DeleteConversation(conv)) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun QuickToolCard(
    category: AiToolCategory,
    isBn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (category) {
        AiToolCategory.CHAT -> Icons.Outlined.ChatBubbleOutline
        AiToolCategory.IMAGE -> Icons.Outlined.Image
        AiToolCategory.VIDEO -> Icons.Outlined.Videocam
        AiToolCategory.VOICE -> Icons.Outlined.GraphicEq
        AiToolCategory.WRITING -> Icons.Outlined.EditNote
        AiToolCategory.CODING -> Icons.Outlined.Code
        AiToolCategory.RESEARCH -> Icons.Outlined.Science
        AiToolCategory.DOCUMENT -> Icons.Outlined.Description
        AiToolCategory.EXPLORER -> Icons.Outlined.Explore
    }
    GlassCard(
        modifier = modifier
            .heightIn(min = 84.dp)
            .testTag("quick_tool_${category.name.lowercase()}"),
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = if (isBn) category.titleBn else category.titleEn,
            tint = MatrixTheme.colors.accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isBn) category.titleBn else category.titleEn,
            style = MaterialTheme.typography.titleMedium,
            color = MatrixTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FavoriteModelCard(
    model: ModelSpec,
    isBn: Boolean,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.width(228.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PricingBadge(tier = model.pricingTier, isBn = isBn)
            Icon(
                imageVector = Icons.Outlined.Star,
                contentDescription = null,
                tint = MatrixTheme.colors.accent,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = model.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MatrixTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isBn) model.descriptionBn else model.descriptionEn,
            style = MaterialTheme.typography.bodyMedium,
            color = MatrixTheme.colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricChip(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MatrixTheme.colors.accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MatrixTheme.colors.textSecondary
        )
    }
}

@Composable
private fun RecentConversationCard(
    conversation: ChatConversationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MatrixTheme.colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = conversation.previewText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MatrixTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                MatrixBadge(text = "${conversation.providerName} • ${conversation.modelId}")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_conv_${conversation.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete conversation",
                    tint = MatrixTheme.colors.textSecondary
                )
            }
        }
    }
}

@Preview(name = "Home Dark")
@Composable
private fun HomeDarkPreview() {
    AiMatrixTheme(themeMode = ThemeMode.DARK) {
        HomeScreen(
            state = HomeUiState(),
            isSignedIn = false,
            onEvent = {},
            onOpenTool = {},
            onOpenConversation = {},
            onSelectModelForChat = {}
        )
    }
}

@Preview(name = "Home Light")
@Composable
private fun HomeLightPreview() {
    AiMatrixTheme(themeMode = ThemeMode.LIGHT) {
        HomeScreen(
            state = HomeUiState(),
            isSignedIn = true,
            onEvent = {},
            onOpenTool = {},
            onOpenConversation = {},
            onSelectModelForChat = {}
        )
    }
}
