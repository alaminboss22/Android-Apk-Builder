package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.AppPreferences
import com.example.data.local.PreferencesRepository
import com.example.data.repository.MatrixRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.BuiltInModelCatalog
import com.example.domain.model.ChatConversationItem
import com.example.domain.model.LocalUsageStats
import com.example.domain.model.ModelSpec
import com.example.domain.model.ProviderConnectionStatus
import com.example.domain.model.UserCustomProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val preferences: AppPreferences = AppPreferences(),
    val conversations: List<ChatConversationItem> = emptyList(),
    val customProviders: List<UserCustomProvider> = emptyList(),
    val favoriteModels: List<ModelSpec> = BuiltInModelCatalog.geminiModels.take(3),
    val availableModelsCount: Int = BuiltInModelCatalog.geminiModels.size,
    val connectedProvidersCount: Int = 1,
    val usageStats: LocalUsageStats = LocalUsageStats(),
    val isOnline: Boolean = true,
    val lastDeletedConversation: ChatConversationItem? = null
)

sealed interface HomeEvent {
    data object CompleteOnboarding : HomeEvent
    data class DeleteConversation(val item: ChatConversationItem) : HomeEvent
    data class ToggleFavoriteModel(val modelId: String) : HomeEvent
    data class SwitchLanguage(val language: AppLanguage) : HomeEvent
}

class HomeViewModel(
    private val repository: MatrixRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _lastDeleted = MutableStateFlow<ChatConversationItem?>(null)

    private val baseDataFlow = combine(
        preferencesRepository.preferencesFlow,
        repository.observeLocalConversations(),
        repository.observeCustomProviders(),
        repository.observeLocalUsageStats()
    ) { prefs, convs, providers, usageStats ->
        Quad(prefs, convs, providers, usageStats)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        baseDataFlow,
        repository.observeOnlineState(),
        _lastDeleted
    ) { quad, online, deleted ->
        val (prefs, convs, providers, usageStats) = quad
        val allModels = repository.buildAvailableModels(providers)
        val favs = allModels.filter { it.id in prefs.favoriteModelIds }
            .ifEmpty { BuiltInModelCatalog.geminiModels.take(3) }
        val connectedCustom = providers.count {
            it.enabled && it.connectionStatus == ProviderConnectionStatus.CONNECTED
        }
        HomeUiState(
            preferences = prefs,
            conversations = convs,
            customProviders = providers,
            favoriteModels = favs,
            availableModelsCount = allModels.size,
            connectedProvidersCount = 1 + connectedCustom,
            usageStats = usageStats,
            isOnline = online,
            lastDeletedConversation = deleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.CompleteOnboarding -> viewModelScope.launch {
                preferencesRepository.setOnboardingCompleted(true)
            }
            is HomeEvent.DeleteConversation -> viewModelScope.launch {
                _lastDeleted.value = event.item
                repository.deleteLocalConversation(event.item.id)
            }
            is HomeEvent.ToggleFavoriteModel -> viewModelScope.launch {
                preferencesRepository.toggleFavoriteModel(event.modelId)
            }
            is HomeEvent.SwitchLanguage -> viewModelScope.launch {
                preferencesRepository.setLanguage(event.language)
            }
        }
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    companion object {
        fun provideFactory(
            repository: MatrixRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(repository, preferencesRepository) }
        }
    }
}
