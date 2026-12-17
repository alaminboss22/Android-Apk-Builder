package com.example.ui.admin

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.UiState
import com.example.data.local.AppPreferences
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.GoogleSignInButton
import com.example.data.remote.signOut
import com.example.data.repository.MatrixRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.ThemeMode
import com.example.ui.theme.AiMatrixTheme
import com.example.ui.theme.ErrorStateCard
import com.example.ui.theme.GlassCard
import com.example.ui.theme.MatrixActionButton
import com.example.ui.theme.MatrixBadge
import com.example.ui.theme.MatrixTheme
import com.example.ui.theme.PricingBadge
import com.example.ui.theme.SearchableModelPickerSheet
import com.example.ui.theme.SkeletonLoaderCard
import com.google.firebase.auth.FirebaseUser

@Composable
fun AdminSettingsRoute(
    settingsViewModel: SettingsViewModel,
    @Suppress("UNUSED_PARAMETER") matrixRepository: MatrixRepository,
    firestoreRepository: FirestoreRepository,
    currentUser: FirebaseUser?,
    onShowSnackbar: (String) -> Unit
) {
    val overview by settingsViewModel.adminOverview.collectAsStateWithLifecycle()
    val prefs = overview.preferences
    val isBn = prefs.language == AppLanguage.BANGLA
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showDefaultModelPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MatrixTheme.colors.background),
        contentPadding = PaddingValues(MatrixTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(MatrixTheme.spacing.md)
    ) {
        item(key = "admin_overview_card") {
            SystemMonitoringOverviewCard(
                overview = overview,
                isBn = isBn,
                onRefreshAllProviders = {
                    settingsViewModel.refreshAllProviders { count ->
                        onShowSnackbar(
                            if (isBn) "$count টি প্রোভাইডার মডেল রিফ্রেশ হয়েছে"
                            else "Refreshed $count provider(s)"
                        )
                    }
                }
            )
        }

        item(key = "provider_health_card") {
            ProviderConnectionHealthCard(
                overview = overview,
                isBn = isBn
            )
        }

        item(key = "usage_logs_card") {
            LocalUsageLogsCard(
                overview = overview,
                isBn = isBn
            )
        }

        item(key = "app_preferences_card") {
            AppPreferencesCard(
                overview = overview,
                onThemeChange = settingsViewModel::setThemeMode,
                onLanguageChange = settingsViewModel::setLanguage,
                onHighThinkingDefaultChange = settingsViewModel::setHighThinkingDefault,
                onOpenDefaultModelPicker = { showDefaultModelPicker = true },
                onReplayOnboarding = {
                    settingsViewModel.replayOnboarding()
                    onShowSnackbar(if (isBn) "গাইড রিসেট হয়েছে" else "Onboarding reset")
                },
                onClearLocalData = {
                    settingsViewModel.clearAllLocalData {
                        onShowSnackbar(
                            if (isBn) "লোকাল ডেটা মুছে ফেলা হয়েছে"
                            else "Local data cleared"
                        )
                    }
                }
            )
        }

        if (currentUser == null) {
            item(key = "auth_gate_card") {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MatrixTheme.colors.primary.copy(alpha = 0.6f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AdminPanelSettings,
                            contentDescription = null,
                            tint = MatrixTheme.colors.accent
                        )
                        Text(
                            text = if (isBn) "ক্লাউড সিঙ্ক ও রোল-ভিত্তিক অ্যাডমিন" else "Cloud Sync & RBAC Admin",
                            style = MaterialTheme.typography.titleLarge,
                            color = MatrixTheme.colors.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isBn) {
                            "উপরের সব লোকাল অ্যাডমিন মনিটরিং ও সেটিংস গেস্ট মোডেই কাজ করে। ক্লাউড Firestore সিঙ্ক ও গ্লোবাল কন্ট্রোলের জন্য Google দিয়ে সাইন ইন করুন।"
                        } else {
                            "System monitoring and local settings work in Guest Mode. Sign in with Google for Firebase Cloud Sync and global admin controls."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    GoogleSignInButton(
                        label = if (isBn) "Google দিয়ে সাইন ইন করুন" else "Sign in with Google",
                        onAuthSuccess = {
                            onShowSnackbar(if (isBn) "সাইন ইন সফল হয়েছে" else "Signed in successfully")
                        },
                        onAuthError = { err -> onShowSnackbar(err) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_btn")
                    )
                }
            }
        } else {
            item(key = "signed_in_dashboard_${currentUser.uid}") {
                key(currentUser.uid) {
                    val cloudVm: AdminCloudViewModel = viewModel(
                        key = currentUser.uid,
                        factory = AdminCloudViewModel.provideFactory(firestoreRepository, currentUser.uid)
                    )
                    AuthenticatedCloudDashboard(
                        user = currentUser,
                        prefs = prefs,
                        cloudVm = cloudVm,
                        onSignOut = {
                            signOut(credentialManager, scope) {
                                onShowSnackbar(
                                    if (isBn) "সাইন আউট সম্পন্ন"
                                    else "Signed out"
                                )
                            }
                        },
                        onShowSnackbar = onShowSnackbar
                    )
                }
            }
        }
    }

    if (showDefaultModelPicker) {
        SearchableModelPickerSheet(
            models = overview.availableModels.filter { !it.supportsImageGen },
            selectedModelId = prefs.defaultModelId,
            isBn = isBn,
            isRefreshing = overview.isRefreshingProviders,
            onRefreshModels = {
                settingsViewModel.refreshAllProviders { count ->
                    onShowSnackbar(if (isBn) "$count টি প্রোভাইডার রিফ্রেশ হয়েছে" else "Refreshed $count provider(s)")
                }
            },
            onSelectModel = { spec ->
                settingsViewModel.setDefaultModelId(spec.id)
                onShowSnackbar(if (isBn) "ডিফল্ট মডেল: ${spec.displayName}" else "Default model: ${spec.displayName}")
            },
            onDismiss = { showDefaultModelPicker = false }
        )
    }
}

@Composable
private fun SystemMonitoringOverviewCard(
    overview: LocalAdminOverview,
    isBn: Boolean,
    onRefreshAllProviders: () -> Unit
) {
    val activeCustom = overview.customProviders.count {
        it.enabled && it.connectionStatus == ProviderConnectionStatus.CONNECTED
    }
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Analytics, contentDescription = null, tint = MatrixTheme.colors.accent)
                Text(
                    text = if (isBn) "অ্যাডমিন সিস্টেম ও মনিটরিং" else "Admin System Overview",
                    style = MaterialTheme.typography.titleLarge,
                    color = MatrixTheme.colors.textPrimary
                )
            }
            MatrixBadge(
                text = if (overview.isOnline) {
                    if (isBn) "অনলাইন" else "Online"
                } else {
                    if (isBn) "অফলাইন" else "Offline"
                },
                color = if (overview.isOnline) MatrixTheme.colors.success else MatrixTheme.colors.error
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AdminStatTile(
                label = if (isBn) "সক্রিয় প্রোভাইডার" else "Providers",
                value = "${1 + activeCustom}/${1 + overview.customProviders.size}"
            )
            AdminStatTile(
                label = if (isBn) "উপলব্ধ মডেল" else "Models",
                value = overview.availableModels.size.toString()
            )
            AdminStatTile(
                label = if (isBn) "API কল" else "Requests",
                value = overview.usageStats.totalRequests.toString()
            )
            AdminStatTile(
                label = if (isBn) "মোট টোকেন" else "Tokens",
                value = overview.usageStats.totalTokens.toString()
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) {
                    "সফল: ${overview.usageStats.successCount} • ত্রুটি: ${overview.usageStats.errorCount} • গড় সময়: ${overview.usageStats.avgLatencyMs}ms"
                } else {
                    "Success: ${overview.usageStats.successCount} • Errors: ${overview.usageStats.errorCount} • Avg: ${overview.usageStats.avgLatencyMs}ms"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTheme.colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (overview.customProviders.isNotEmpty()) {
                OutlinedButton(
                    onClick = onRefreshAllProviders,
                    enabled = !overview.isRefreshingProviders,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    if (overview.isRefreshingProviders) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(if (isBn) "রিফ্রেশ" else "Refresh")
                }
            }
        }
    }
}

@Composable
private fun AdminStatTile(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MatrixTheme.colors.accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MatrixTheme.colors.textSecondary
        )
    }
}

@Composable
private fun ProviderConnectionHealthCard(
    overview: LocalAdminOverview,
    isBn: Boolean
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Hub, contentDescription = null, tint = MatrixTheme.colors.accent)
            Text(
                text = if (isBn) "API সংযোগ ও প্রোভাইডার স্ট্যাটাস" else "Provider Connection Status",
                style = MaterialTheme.typography.titleMedium,
                color = MatrixTheme.colors.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Google Gemini (Built-in)", color = MatrixTheme.colors.textPrimary)
                Text(
                    text = if (isBn) "৫টি মডেল সক্রিয়" else "5 built-in models active",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixTheme.colors.textSecondary
                )
            }
            MatrixBadge(
                text = if (isBn) "সংযুক্ত" else "Connected",
                color = MatrixTheme.colors.success
            )
        }

        overview.customProviders.forEach { cfg ->
            Spacer(modifier = Modifier.height(6.dp))
            val (badgeText, badgeColor) = when (cfg.connectionStatus) {
                ProviderConnectionStatus.CONNECTED ->
                    (if (isBn) "সংযুক্ত (${cfg.detectedModels.size})" else "Connected (${cfg.detectedModels.size})") to MatrixTheme.colors.success
                ProviderConnectionStatus.CONNECTING ->
                    (if (isBn) "সংযোগ হচ্ছে" else "Connecting") to MatrixTheme.colors.primary
                ProviderConnectionStatus.ERROR ->
                    (if (isBn) "ত্রুটি" else "Error") to MatrixTheme.colors.error
                ProviderConnectionStatus.UNTESTED ->
                    (if (isBn) "অপরীক্ষিত" else "Untested") to MatrixTheme.colors.textSecondary
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${cfg.providerName} (${cfg.providerType.displayName})",
                        color = MatrixTheme.colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (cfg.modelName.isNotBlank()) "Model: ${cfg.modelName}" else cfg.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixTheme.colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MatrixBadge(text = badgeText, color = badgeColor)
            }
        }
    }
}

@Composable
private fun LocalUsageLogsCard(
    overview: LocalAdminOverview,
    isBn: Boolean
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (isBn) "সাম্প্রতিক জেনারেশন ও API লগ" else "Recent API & Generation Logs",
            style = MaterialTheme.typography.titleMedium,
            color = MatrixTheme.colors.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (overview.usageStats.recentLogs.isEmpty()) {
            Text(
                text = if (isBn) "এখনও কোনো API রিকোয়েস্ট রেকর্ড করা হয়নি।" else "No API requests recorded yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MatrixTheme.colors.textSecondary
            )
        } else {
            overview.usageStats.recentLogs.take(8).forEach { log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${log.module} • ${log.model}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MatrixTheme.colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${log.provider} • ${log.estimatedTokens} tok • ${log.latencyMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MatrixTheme.colors.textSecondary
                        )
                    }
                    MatrixBadge(
                        text = log.status,
                        color = if (log.status == "SUCCESS") MatrixTheme.colors.success else MatrixTheme.colors.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AppPreferencesCard(
    overview: LocalAdminOverview,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onHighThinkingDefaultChange: (Boolean) -> Unit,
    onOpenDefaultModelPicker: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onClearLocalData: () -> Unit
) {
    val prefs = overview.preferences
    val isBn = prefs.language == AppLanguage.BANGLA
    val selectedModel = overview.availableModels.firstOrNull { it.id == prefs.defaultModelId }
        ?: overview.availableModels.first()

    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, tint = MatrixTheme.colors.accent)
            Text(
                text = if (isBn) "ফিচার, থিম ও ডিফল্ট মডেল সেটিংস" else "Feature, Theme & Model Settings",
                style = MaterialTheme.typography.titleLarge,
                color = MatrixTheme.colors.textPrimary
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isBn) "ডিফল্ট চ্যাট মডেল" else "Default Chat Model",
            style = MaterialTheme.typography.labelMedium,
            color = MatrixTheme.colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
            onClick = onOpenDefaultModelPicker,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(selectedModel.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${selectedModel.customProviderLabel ?: selectedModel.providerType.displayName} • ${selectedModel.rawModelId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixTheme.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            PricingBadge(tier = selectedModel.pricingTier, isBn = isBn)
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Pick default model")
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isBn) "ডিফল্ট High Thinking মোড" else "Default High Thinking",
                color = MatrixTheme.colors.textPrimary
            )
            Switch(
                checked = prefs.highThinkingDefault,
                onCheckedChange = onHighThinkingDefaultChange
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isBn) "থিম নির্বাচন" else "Theme",
            style = MaterialTheme.typography.labelMedium,
            color = MatrixTheme.colors.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = prefs.themeMode == mode,
                    onClick = { onThemeChange(mode) },
                    label = {
                        Text(
                            when (mode) {
                                ThemeMode.DARK -> if (isBn) "ডার্ক" else "Dark"
                                ThemeMode.LIGHT -> if (isBn) "লাইট" else "Light"
                                ThemeMode.SYSTEM -> if (isBn) "সিস্টেম" else "System"
                            }
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isBn) "ভাষা (Language)" else "Language",
            style = MaterialTheme.typography.labelMedium,
            color = MatrixTheme.colors.textSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = prefs.language == lang,
                    onClick = { onLanguageChange(lang) },
                    label = { Text(lang.label) },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onReplayOnboarding,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(if (isBn) "গাইড দেখুন" else "Show Guide")
            }
            OutlinedButton(
                onClick = onClearLocalData,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("clear_local_data_btn")
            ) {
                Text(if (isBn) "লোকাল ডেটা মুছুন" else "Clear Local Data")
            }
        }
    }
}

@Composable
private fun AuthenticatedCloudDashboard(
    user: FirebaseUser,
    prefs: AppPreferences,
    cloudVm: AdminCloudViewModel,
    onSignOut: () -> Unit,
    onShowSnackbar: (String) -> Unit
) {
    val isBn = prefs.language == AppLanguage.BANGLA
    val dashState by cloudVm.dashboardState.collectAsStateWithLifecycle()
    val usageState by cloudVm.usageLogsState.collectAsStateWithLifecycle()
    val actionMsg by cloudVm.actionMessage.collectAsStateWithLifecycle()

    var showAddProviderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(actionMsg) {
        if (actionMsg != null) {
            onShowSnackbar(actionMsg!!)
            cloudVm.clearMessage()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName ?: (user.email ?: "Signed-in User"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MatrixTheme.colors.textPrimary
                    )
                    Text(
                        text = user.email.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textSecondary
                    )
                }
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("sign_out_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = "Sign out",
                        tint = MatrixTheme.colors.error
                    )
                }
            }
        }

        when (val state = dashState) {
            is UiState.Loading -> SkeletonLoaderCard(lines = 4)
            is UiState.Error -> ErrorStateCard(
                title = "Firestore Error",
                message = state.message,
                retryLabel = if (isBn) "ঠিক আছে" else "Dismiss",
                onRetry = {}
            )
            is UiState.Success -> {
                val data = state.data
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = MatrixTheme.colors.accent)
                        MatrixBadge(
                            text = if (data.isAdmin) {
                                if (isBn) "সুপার অ্যাডমিন অ্যাক্সেস" else "Super Admin Access"
                            } else {
                                if (isBn) "স্ট্যান্ডার্ড ক্লাউড ব্যবহারকারী" else "Standard Cloud User"
                            },
                            color = if (data.isAdmin) MatrixTheme.colors.primary else MatrixTheme.colors.accent
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (data.isAdmin) {
                            if (isBn) "আপনি গ্লোবাল প্রোভাইডার, মডেল এবং সিস্টেম কনফিগারেশন পরিচালনা করতে পারবেন।"
                            else "You have full RBAC permission to manage global providers, models, and system settings."
                        } else {
                            if (isBn) "আপনার ব্যক্তিগত চ্যাট ও ব্যবহার লগ ক্লাউডে সিঙ্ক হচ্ছে। অ্যাডমিন পরিবর্তনের জন্য অ্যাডমিন রোল প্রয়োজন।"
                            else "Your personal configs and usage logs are synced to Firestore. Admin edits require an admin role."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MatrixTheme.colors.textSecondary
                    )
                }

                if (usageState is UiState.Success) {
                    val logs = (usageState as UiState.Success).data
                    val totalTokens = logs.sumOf { it.estimatedTokens }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isBn) "ক্লাউড ব্যবহার ও টোকেন অ্যানালিটিক্স" else "Cloud Usage & Token Tracking",
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${if (isBn) "মোট রিকোয়েস্ট" else "Requests"}: ${logs.size}",
                                color = MatrixTheme.colors.accent
                            )
                            Text(
                                text = "${if (isBn) "মোট টোকেন" else "Est. Tokens"}: $totalTokens",
                                color = MatrixTheme.colors.primary
                            )
                        }
                    }
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBn) "গ্লোবাল AI প্রোভাইডার (${data.providers.size})" else "Global AI Providers (${data.providers.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixTheme.colors.textPrimary
                        )
                        if (data.isAdmin) {
                            IconButton(onClick = { showAddProviderDialog = true }) {
                                Icon(Icons.Outlined.Add, contentDescription = "Add global provider")
                            }
                        }
                    }
                    if (data.providers.isEmpty()) {
                        Text(
                            text = if (isBn) "কোনো গ্লোবাল প্রোভাইডার Firestore-এ যোগ করা হয়নি।" else "No global providers configured in Firestore yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MatrixTheme.colors.textSecondary
                        )
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                        data.providers.forEach { prov ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(prov.name, color = MatrixTheme.colors.textPrimary)
                                    Text(
                                        text = "${prov.providerType} • ${prov.baseUrl}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MatrixTheme.colors.textSecondary
                                    )
                                }
                                if (data.isAdmin) {
                                    Switch(
                                        checked = prov.enabled,
                                        onCheckedChange = {
                                            cloudVm.upsertProvider(
                                                providerId = prov.id,
                                                name = prov.name,
                                                type = prov.providerType,
                                                baseUrl = prov.baseUrl,
                                                enabled = !prov.enabled,
                                                defaultProvider = prov.defaultProvider
                                            )
                                        }
                                    )
                                    IconButton(onClick = { cloudVm.deleteProvider(prov.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete provider")
                                    }
                                }
                            }
                        }
                    }
                }

                if (data.isAdmin) {
                    val existing = data.appSettings
                    var appName by remember(existing) { mutableStateOf(existing?.appName ?: "AI MATRIX") }
                    var tagline by remember(existing) { mutableStateOf(existing?.tagline ?: "One Matrix. Many Possibilities.") }
                    var defaultModel by remember(existing) { mutableStateOf(existing?.defaultModelId ?: "gemini-4-hydrogen") }
                    var maintenance by remember(existing) { mutableStateOf(existing?.maintenanceMode ?: false) }
                    var guestAllowed by remember(existing) { mutableStateOf(existing?.allowGuestMode ?: true) }
                    var rateLimit by remember(existing) { mutableStateOf((existing?.rateLimitPerMinute ?: 60L).toString()) }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (isBn) "সিস্টেম, ব্র্যান্ডিং ও সিকিউরিটি সেটিংস" else "System, Branding & Rate Limits",
                            style = MaterialTheme.typography.titleMedium,
                            color = MatrixTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = appName,
                            onValueChange = { appName = it },
                            label = { Text("App Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = tagline,
                            onValueChange = { tagline = it },
                            label = { Text("Tagline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = defaultModel,
                            onValueChange = { defaultModel = it },
                            label = { Text("Default Model ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = rateLimit,
                            onValueChange = { rateLimit = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Rate Limit / min") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Allow Guest Mode", color = MatrixTheme.colors.textPrimary)
                            Switch(checked = guestAllowed, onCheckedChange = { guestAllowed = it })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Maintenance Mode", color = MatrixTheme.colors.textPrimary)
                            Switch(checked = maintenance, onCheckedChange = { maintenance = it })
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        MatrixActionButton(
                            text = if (isBn) "সিস্টেম সেটিংস সংরক্ষণ" else "Save System Settings",
                            onClick = {
                                cloudVm.saveAppSettings(
                                    appName = appName,
                                    tagline = tagline,
                                    defaultModelId = defaultModel,
                                    maintenanceMode = maintenance,
                                    allowGuestMode = guestAllowed,
                                    rateLimit = rateLimit.toIntOrNull() ?: 60
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            UiState.Idle -> Unit
        }
    }

    if (showAddProviderDialog) {
        var name by remember { mutableStateOf("Google Gemini") }
        var type by remember { mutableStateOf("GEMINI") }
        var url by remember { mutableStateOf("https://firebase.ai") }
        AlertDialog(
            onDismissRequest = { showAddProviderDialog = false },
            title = { Text(if (isBn) "নতুন গ্লোবাল প্রোভাইডার" else "Add Global Provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Type (GEMINI/OPENAI/GROQ)") })
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Base URL") })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val docId = "prov_${System.currentTimeMillis()}"
                        cloudVm.upsertProvider(docId, name, type.uppercase(), url, enabled = true, defaultProvider = false)
                        showAddProviderDialog = false
                    }
                ) {
                    Text(if (isBn) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddProviderDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Preview(name = "Settings Dark")
@Composable
private fun SettingsDarkPreview() {
    AiMatrixTheme(themeMode = ThemeMode.DARK) {
        Column(
            modifier = Modifier
                .background(MatrixTheme.colors.background)
                .padding(16.dp)
        ) {
            AppPreferencesCard(
                overview = LocalAdminOverview(),
                onThemeChange = {},
                onLanguageChange = {},
                onHighThinkingDefaultChange = {},
                onOpenDefaultModelPicker = {},
                onReplayOnboarding = {},
                onClearLocalData = {}
            )
        }
    }
}

@Preview(name = "Settings Light")
@Composable
private fun SettingsLightPreview() {
    AiMatrixTheme(themeMode = ThemeMode.LIGHT) {
        Column(
            modifier = Modifier
                .background(MatrixTheme.colors.background)
                .padding(16.dp)
        ) {
            AppPreferencesCard(
                overview = LocalAdminOverview(),
                onThemeChange = {},
                onLanguageChange = {},
                onHighThinkingDefaultChange = {},
                onOpenDefaultModelPicker = {},
                onReplayOnboarding = {},
                onClearLocalData = {}
            )
        }
    }
}
