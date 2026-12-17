package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.remote.authStateFlow
import com.example.di.AppContainer
import com.example.domain.model.AiToolCategory
import com.example.domain.model.AppLanguage
import com.example.ui.admin.AdminSettingsRoute
import com.example.ui.admin.SettingsViewModel
import com.example.ui.chat.ChatEvent
import com.example.ui.chat.ChatRoute
import com.example.ui.chat.ChatViewModel
import com.example.ui.home.HomeRoute
import com.example.ui.home.HomeViewModel
import com.example.ui.studios.StudioTab
import com.example.ui.studios.StudiosRoute
import com.example.ui.studios.StudiosViewModel
import com.example.ui.theme.MatrixTheme
import com.example.ui.tools.ToolTab
import com.example.ui.tools.ToolsRoute
import com.example.ui.tools.ToolsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class MatrixDestination(
    val titleBn: String,
    val titleEn: String,
    val icon: ImageVector
) {
    HOME("হোম", "Home", Icons.Outlined.Home),
    CHAT("চ্যাট", "Chat", Icons.Outlined.ChatBubbleOutline),
    STUDIOS("স্টুডিও", "Studios", Icons.Outlined.AutoAwesome),
    TOOLS("টুলস", "Tools", Icons.Outlined.Build),
    ADMIN("অ্যাডমিন", "Admin", Icons.Outlined.AdminPanelSettings)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatrixApp(container: AppContainer) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val prefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.local.AppPreferences()
    )
    val isBn = prefs.language == AppLanguage.BANGLA
    val isImeVisible = WindowInsets.isImeVisible

    var currentDest by rememberSaveable { mutableStateOf(MatrixDestination.HOME) }
    var requestedStudioTab by remember { mutableStateOf<StudioTab?>(null) }
    var requestedToolTab by remember { mutableStateOf<ToolTab?>(null) }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.provideFactory(
            repository = container.matrixRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val chatViewModel: ChatViewModel = viewModel(
        factory = ChatViewModel.provideFactory(
            repository = container.matrixRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val studiosViewModel: StudiosViewModel = viewModel(
        factory = StudiosViewModel.provideFactory(
            repository = container.matrixRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val toolsViewModel: ToolsViewModel = viewModel(
        factory = ToolsViewModel.provideFactory(
            repository = container.matrixRepository,
            preferencesRepository = container.preferencesRepository
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.provideFactory(
            preferencesRepository = container.preferencesRepository,
            matrixRepository = container.matrixRepository
        )
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showSnackbar: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentDest != MatrixDestination.HOME) {
        currentDest = MatrixDestination.HOME
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MatrixTheme.colors.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MatrixTheme.colors.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                // Critical Android Keyboard Fix: automatically hide bottom navigation while IME is open
                if (!useRail && !isImeVisible) {
                    NavigationBar(
                        containerColor = MatrixTheme.colors.glassSurface,
                        contentColor = MatrixTheme.colors.textPrimary
                    ) {
                        MatrixDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = if (isBn) dest.titleBn else dest.titleEn
                                    )
                                },
                                label = {
                                    Text(if (isBn) dest.titleBn else dest.titleEn, maxLines = 1)
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MatrixTheme.colors.accent,
                                    selectedTextColor = MatrixTheme.colors.accent,
                                    indicatorColor = MatrixTheme.colors.primary.copy(alpha = 0.22f),
                                    unselectedIconColor = MatrixTheme.colors.textSecondary,
                                    unselectedTextColor = MatrixTheme.colors.textSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MatrixTheme.colors.glassSurface
                    ) {
                        MatrixDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = if (isBn) dest.titleBn else dest.titleEn
                                    )
                                },
                                label = {
                                    Text(if (isBn) dest.titleBn else dest.titleEn, maxLines = 1)
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MatrixTheme.colors.accent,
                                    selectedTextColor = MatrixTheme.colors.accent,
                                    indicatorColor = MatrixTheme.colors.primary.copy(alpha = 0.22f),
                                    unselectedIconColor = MatrixTheme.colors.textSecondary,
                                    unselectedTextColor = MatrixTheme.colors.textSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                val navigateToCategory: (AiToolCategory) -> Unit = { category ->
                    when (category) {
                        AiToolCategory.CHAT -> currentDest = MatrixDestination.CHAT
                        AiToolCategory.IMAGE -> {
                            requestedStudioTab = StudioTab.IMAGE
                            currentDest = MatrixDestination.STUDIOS
                        }
                        AiToolCategory.VIDEO -> {
                            requestedStudioTab = StudioTab.VIDEO
                            currentDest = MatrixDestination.STUDIOS
                        }
                        AiToolCategory.VOICE -> {
                            requestedStudioTab = StudioTab.VOICE
                            currentDest = MatrixDestination.STUDIOS
                        }
                        AiToolCategory.WRITING -> {
                            requestedToolTab = ToolTab.WRITING
                            currentDest = MatrixDestination.TOOLS
                        }
                        AiToolCategory.CODING -> {
                            requestedToolTab = ToolTab.CODING
                            currentDest = MatrixDestination.TOOLS
                        }
                        AiToolCategory.RESEARCH -> {
                            requestedToolTab = ToolTab.RESEARCH
                            currentDest = MatrixDestination.TOOLS
                        }
                        AiToolCategory.DOCUMENT -> {
                            requestedToolTab = ToolTab.DOCUMENT
                            currentDest = MatrixDestination.TOOLS
                        }
                        AiToolCategory.EXPLORER -> {
                            requestedToolTab = ToolTab.EXPLORER
                            currentDest = MatrixDestination.TOOLS
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentDest) {
                        MatrixDestination.HOME -> HomeRoute(
                            viewModel = homeViewModel,
                            isSignedIn = currentUser != null,
                            onOpenTool = navigateToCategory,
                            onOpenConversation = { convId ->
                                chatViewModel.onEvent(ChatEvent.OpenConversation(convId))
                                currentDest = MatrixDestination.CHAT
                            },
                            onSelectModelForChat = { modelId ->
                                chatViewModel.onEvent(ChatEvent.SelectModel(modelId))
                                currentDest = MatrixDestination.CHAT
                            }
                        )

                        MatrixDestination.CHAT -> ChatRoute(
                            viewModel = chatViewModel,
                            onOpenTool = navigateToCategory,
                            onShowSnackbar = showSnackbar
                        )

                        MatrixDestination.STUDIOS -> StudiosRoute(
                            viewModel = studiosViewModel,
                            initialTab = requestedStudioTab,
                            onShowSnackbar = showSnackbar
                        )

                        MatrixDestination.TOOLS -> ToolsRoute(
                            viewModel = toolsViewModel,
                            initialTab = requestedToolTab,
                            onSelectModelForChat = { modelId ->
                                chatViewModel.onEvent(ChatEvent.SelectModel(modelId))
                                currentDest = MatrixDestination.CHAT
                            },
                            onShowSnackbar = showSnackbar
                        )

                        MatrixDestination.ADMIN -> AdminSettingsRoute(
                            settingsViewModel = settingsViewModel,
                            matrixRepository = container.matrixRepository,
                            firestoreRepository = container.firestoreRepository,
                            currentUser = currentUser,
                            onShowSnackbar = showSnackbar
                        )
                    }
                }
            }
        }
    }
}
