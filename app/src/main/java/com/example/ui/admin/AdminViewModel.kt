package com.example.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.MatrixLogger
import com.example.core.UiState
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.remote.FirestoreAiModel
import com.example.data.remote.FirestoreAppSettings
import com.example.data.remote.FirestoreProviderConfig
import com.example.data.remote.FirestoreRepository
import com.example.data.remote.FirestoreUsageLog
import com.example.data.repository.MatrixRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.LocalUsageStats
import com.example.domain.model.ModelSpec
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserCustomProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LocalAdminOverview(
    val preferences: AppPreferences = AppPreferences(),
    val customProviders: List<UserCustomProvider> = emptyList(),
    val availableModels: List<ModelSpec> = BuiltInModelCatalog.geminiModels,
    val usageStats: LocalUsageStats = LocalUsageStats(),
    val isOnline: Boolean = true,
    val isRefreshingProviders: Boolean = false
)

class SettingsViewModel(
    private val preferencesRepository: PreferencesRepository,
    private val matrixRepository: MatrixRepository
) : ViewModel() {

    private val _isRefreshingProviders = MutableStateFlow(false)

    val preferences: StateFlow<AppPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AppPreferences()
        )

    private val baseAdminFlow = combine(
        preferencesRepository.preferencesFlow,
        matrixRepository.observeCustomProviders(),
        matrixRepository.observeLocalUsageStats(),
        matrixRepository.observeOnlineState()
    ) { prefs, providers, usage, online ->
        Quad(prefs, providers, usage, online)
    }

    val adminOverview: StateFlow<LocalAdminOverview> = combine(
        baseAdminFlow,
        _isRefreshingProviders
    ) { quad, refreshing ->
        val (prefs, providers, usage, online) = quad
        LocalAdminOverview(
            preferences = prefs,
            customProviders = providers,
            availableModels = matrixRepository.buildAvailableModels(providers),
            usageStats = usage,
            isOnline = online,
            isRefreshingProviders = refreshing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LocalAdminOverview()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { preferencesRepository.setLanguage(language) }
    }

    fun setDefaultModelId(modelId: String) {
        viewModelScope.launch { preferencesRepository.setDefaultModelId(modelId) }
    }

    fun setHighThinkingDefault(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHighThinkingDefault(enabled) }
    }

    fun refreshAllProviders(onDone: (Int) -> Unit) {
        viewModelScope.launch {
            _isRefreshingProviders.value = true
            val count = matrixRepository.refreshAllEnabledProviders()
            _isRefreshingProviders.value = false
            onDone(count)
        }
    }

    fun replayOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingCompleted(false) }
    }

    fun clearAllLocalData(onComplete: () -> Unit) {
        viewModelScope.launch {
            matrixRepository.clearAllLocalData()
            preferencesRepository.resetAll()
            onComplete()
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        fun provideFactory(
            preferencesRepository: PreferencesRepository,
            matrixRepository: MatrixRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(preferencesRepository, matrixRepository) }
        }
    }
}

data class AdminDashboardData(
    val isAdmin: Boolean = false,
    val providers: List<FirestoreProviderConfig> = emptyList(),
    val models: List<FirestoreAiModel> = emptyList(),
    val appSettings: FirestoreAppSettings? = null,
    val usageLogs: List<FirestoreUsageLog> = emptyList()
)

class AdminCloudViewModel(
    private val firestoreRepository: FirestoreRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val dashboardState: StateFlow<UiState<AdminDashboardData>> = combine(
        _isAdmin,
        firestoreRepository.observeGlobalProviders(),
        firestoreRepository.observeGlobalModels(),
        firestoreRepository.observeAppSettings()
    ) { isAdmin, providers, models, settings ->
        AdminDashboardData(
            isAdmin = isAdmin,
            providers = providers,
            models = models,
            appSettings = settings,
            usageLogs = emptyList()
        )
    }.combine(
        _isAdmin.map { adminFlag -> adminFlag }
    ) { data, _ -> data }
        .map<AdminDashboardData, UiState<AdminDashboardData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            MatrixLogger.w("AdminCloudVM", "Error observing admin dashboard", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load cloud configuration"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UiState.Loading
        )

    private val _usageLogsState = MutableStateFlow<UiState<List<FirestoreUsageLog>>>(UiState.Loading)
    val usageLogsState: StateFlow<UiState<List<FirestoreUsageLog>>> = _usageLogsState.asStateFlow()

    init {
        viewModelScope.launch {
            val admin = firestoreRepository.checkIsAdmin()
            _isAdmin.value = admin
            firestoreRepository.observeUsageLogs(isAdmin = admin, userId = currentUserId)
                .map<List<FirestoreUsageLog>, UiState<List<FirestoreUsageLog>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    emit(UiState.Error(root.message ?: "Failed to load usage logs"))
                }
                .collect { _usageLogsState.value = it }
        }
    }

    fun upsertProvider(
        providerId: String,
        name: String,
        type: String,
        baseUrl: String,
        enabled: Boolean,
        defaultProvider: Boolean
    ) {
        viewModelScope.launch {
            val res = firestoreRepository.upsertGlobalProvider(
                providerId = providerId,
                name = name,
                providerType = type,
                baseUrl = baseUrl,
                enabled = enabled,
                defaultProvider = defaultProvider
            )
            _actionMessage.value = res.fold(
                onSuccess = { "Provider saved to Firestore" },
                onFailure = { it.localizedMessage ?: "Failed to save provider" }
            )
        }
    }

    fun deleteProvider(providerId: String) {
        viewModelScope.launch {
            val res = firestoreRepository.deleteGlobalProvider(providerId)
            _actionMessage.value = res.fold(
                onSuccess = { "Provider deleted" },
                onFailure = { it.localizedMessage ?: "Delete failed" }
            )
        }
    }

    fun upsertModel(
        docId: String,
        providerId: String,
        modelId: String,
        displayName: String,
        category: String,
        enabled: Boolean
    ) {
        viewModelScope.launch {
            val res = firestoreRepository.upsertGlobalModel(
                docId = docId,
                providerId = providerId,
                modelId = modelId,
                displayName = displayName,
                category = category,
                enabled = enabled,
                supportsVision = true,
                supportsThinking = true
            )
            _actionMessage.value = res.fold(
                onSuccess = { "Model saved to Firestore" },
                onFailure = { it.localizedMessage ?: "Failed to save model" }
            )
        }
    }

    fun saveAppSettings(
        appName: String,
        tagline: String,
        defaultModelId: String,
        maintenanceMode: Boolean,
        allowGuestMode: Boolean,
        rateLimit: Int
    ) {
        viewModelScope.launch {
            val res = firestoreRepository.saveAppSettings(
                appName = appName,
                tagline = tagline,
                defaultProviderId = "prov_gemini",
                defaultModelId = defaultModelId,
                maintenanceMode = maintenanceMode,
                allowGuestMode = allowGuestMode,
                rateLimitPerMinute = rateLimit
            )
            _actionMessage.value = res.fold(
                onSuccess = { "System settings saved" },
                onFailure = { it.localizedMessage ?: "Failed to save settings" }
            )
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    companion object {
        fun provideFactory(
            firestoreRepository: FirestoreRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { AdminCloudViewModel(firestoreRepository, currentUserId) }
        }
    }
}
