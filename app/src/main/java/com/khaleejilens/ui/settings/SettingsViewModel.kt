package com.khaleejilens.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.glossary.Glossary
import com.khaleejilens.data.provider.ModelCatalog
import com.khaleejilens.data.provider.ModelCatalogParser
import com.khaleejilens.data.provider.ModelEntry
import com.khaleejilens.data.provider.ProviderConfig
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.data.provider.ProviderRegistry
import com.khaleejilens.data.repository.TranslationRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.ScreenScope
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.data.settings.ThemeMode
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Register
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ConnectionTest {
    data object Idle : ConnectionTest
    data object Running : ConnectionTest
    data class Ok(val latencyMs: Long, val model: String) : ConnectionTest
    data class Failed(val message: String) : ConnectionTest
}

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val keyDraft: String = "",
    val showKey: Boolean = false,
    val modelDraft: String = "",
    val baseUrlDraft: String = "",
    val keyStatus: String? = null,
    val test: ConnectionTest = ConnectionTest.Idle,
    val models: List<ModelEntry> = emptyList(),
    val loadingModels: Boolean = false,
    /** What the saved key itself allows, named under the model list. */
    val keySummary: String? = null,
    /** False when the key cannot pay for a paid model; null when the provider does not say. */
    val canSpend: Boolean? = null,
    val correctionCount: Int = 0,
    val historyCount: Int = 0,
    val message: String? = null,
    val busy: Boolean = false,
)

/**
 * Case- and punctuation-insensitive search for the model picker: every whitespace-separated
 * token must appear somewhere in the model id, so "sonnet claude" finds
 * "anthropic/claude-sonnet-4.5" and "gpt 4o" finds "gpt-4o-mini".
 */
internal fun filterModels(models: List<String>, query: String): List<String> {
    val tokens = query.lowercase().split(Regex("\\s+"))
        .map { token -> token.filter { it.isLetterOrDigit() } }
        .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return models
    return models.filter { id ->
        val haystack = id.lowercase().filter { it.isLetterOrDigit() }
        tokens.all(haystack::contains)
    }
}

/** The same search, keeping each row's Free/Paid badge with the id it belongs to. */
internal fun filterModelEntries(entries: List<ModelEntry>, query: String): List<ModelEntry> {
    val tokens = query.lowercase().split(Regex("\\s+"))
        .map { token -> token.filter { it.isLetterOrDigit() } }
        .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return entries
    return entries.filter { entry ->
        val haystack = entry.id.lowercase().filter { it.isLetterOrDigit() }
        tokens.all(haystack::contains)
    }
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val translations: TranslationRepository,
    private val providers: ProviderRegistry,
) : ViewModel() {

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _ui.update { current ->
                    current.copy(
                        settings = settings,
                        modelDraft = if (current.settings.provider != settings.provider || current.modelDraft.isBlank()) {
                            settings.model
                        } else {
                            current.modelDraft
                        },
                        baseUrlDraft = if (current.settings.provider != settings.provider || current.baseUrlDraft.isBlank()) {
                            settings.baseUrl
                        } else {
                            current.baseUrlDraft
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            translations.corrections().collect { list ->
                _ui.update { it.copy(correctionCount = list.size) }
            }
        }
        viewModelScope.launch {
            translations.history.collect { list ->
                _ui.update { it.copy(historyCount = list.size) }
            }
        }
    }

    fun selectProvider(kind: ProviderKind) = viewModelScope.launch {
        if (kind == _ui.value.settings.provider) return@launch
        val alreadyStored = settingsRepo.hasKey(kind)
        settingsRepo.setProvider(kind)
        val stored = settingsRepo.current()
        _ui.update {
            it.copy(
                modelDraft = stored.model,
                baseUrlDraft = stored.baseUrl,
                keyDraft = "",
                showKey = false,
                keyStatus = if (alreadyStored) {
                    "${kind.label} is already in the vault — key, model and endpoint loaded."
                } else {
                    null
                },
                models = emptyList(),
                keySummary = null,
                canSpend = null,
                test = ConnectionTest.Idle,
            )
        }
    }

    fun onKeyDraft(value: String) = _ui.update { it.copy(keyDraft = value, keyStatus = null) }

    fun toggleShowKey() = _ui.update { it.copy(showKey = !it.showKey) }

    fun onModelDraft(value: String) = _ui.update { it.copy(modelDraft = value) }

    fun onBaseUrlDraft(value: String) = _ui.update { it.copy(baseUrlDraft = value) }

    fun saveKey() {
        val draft = _ui.value.keyDraft.trim()
        if (draft.isEmpty()) {
            _ui.update { it.copy(keyStatus = "Enter a key first, or clear the stored one below.") }
            return
        }
        viewModelScope.launch {
            val kind = _ui.value.settings.provider
            settingsRepo.saveKey(kind, draft)
            _ui.update {
                it.copy(
                    keyDraft = "",
                    showKey = false,
                    keyStatus = "Key saved and encrypted on this device.",
                    test = ConnectionTest.Idle,
                )
            }
        }
    }

    fun clearKey() = viewModelScope.launch {
        settingsRepo.saveKey(_ui.value.settings.provider, "")
        _ui.update { it.copy(keyStatus = "Stored key removed.", test = ConnectionTest.Idle) }
    }

    fun saveModel() = viewModelScope.launch {
        val model = _ui.value.modelDraft.trim()
        settingsRepo.setModel(model)
        _ui.update { it.copy(message = "Model set to ${model.ifBlank { it.settings.provider.defaultModel }}") }
    }

    fun saveBaseUrl() = viewModelScope.launch {
        settingsRepo.setBaseUrl(_ui.value.baseUrlDraft.trim())
        _ui.update { it.copy(message = "Endpoint saved") }
    }

    fun setModelNow(model: String) = viewModelScope.launch {
        settingsRepo.setModel(model)
        _ui.update { it.copy(modelDraft = model, test = ConnectionTest.Idle) }
    }

    /** Asks the provider which models the saved key may call, so the picker can offer real ones. */
    fun loadModels() = viewModelScope.launch {
        val state = _ui.value
        val key = state.keyDraft.trim().ifBlank { settingsRepo.readKey(state.settings.provider) }
        if (key.isBlank() && !state.settings.provider.keyOptional) {
            _ui.update {
                it.copy(
                    models = ModelCatalogParser.curated(it.settings.provider).entries,
                    keySummary = null,
                    canSpend = null,
                    message = "Showing suggested models. Save a key to load the exact list.",
                )
            }
            return@launch
        }
        _ui.update { it.copy(loadingModels = true) }
        val config = ProviderConfig(
            kind = state.settings.provider,
            apiKey = key,
            baseUrl = state.baseUrlDraft.trim(),
            model = state.modelDraft.trim(),
            maxTokens = 16,
            temperature = 0.1,
        )
        val catalog = try {
            providers.loadCatalog(config)
        } catch (e: Exception) {
            ModelCatalog()
        }
        _ui.update {
            val entries = catalog.entries.ifEmpty {
                ModelCatalogParser.curated(it.settings.provider).entries
            }
            it.copy(
                loadingModels = false,
                models = entries,
                keySummary = catalog.key?.summary,
                canSpend = catalog.key?.canSpend,
                message = when {
                    catalog.entries.isEmpty() -> "Could not list models for this key — showing suggested ones instead."
                    catalog.freeCount > 0 -> "Found ${catalog.entries.size} models for this key — ${catalog.freeCount} free, ${catalog.paidCount} paid."
                    else -> "Found ${catalog.entries.size} models for this key. Tap one to use it."
                },
            )
        }
    }

    fun testConnection() = viewModelScope.launch {
        val state = _ui.value
        _ui.update { it.copy(test = ConnectionTest.Running) }
        val key = state.keyDraft.trim().ifBlank { settingsRepo.readKey(state.settings.provider) }
        if (key.isBlank() && !state.settings.provider.keyOptional) {
            _ui.update { it.copy(test = ConnectionTest.Failed("No API key for ${state.settings.provider.label}.")) }
            return@launch
        }
        val config = ProviderConfig(
            kind = state.settings.provider,
            apiKey = key,
            baseUrl = state.baseUrlDraft.trim(),
            model = state.modelDraft.trim(),
            maxTokens = 16,
            temperature = 0.1,
        )
        val started = System.currentTimeMillis()
        try {
            val reply = providers.providerFor(config.kind).complete(
                config,
                "You are a connection check. Answer with one word.",
                "Reply with OK.",
            )
            val latency = System.currentTimeMillis() - started
            _ui.update {
                it.copy(
                    test = ConnectionTest.Ok(latency, config.effectiveModel),
                    message = "Provider answered: ${reply.take(40)}",
                )
            }
        } catch (e: ProviderException) {
            _ui.update { it.copy(test = ConnectionTest.Failed(e.message ?: "Provider rejected the request.")) }
        } catch (e: Exception) {
            _ui.update { it.copy(test = ConnectionTest.Failed(e.message ?: "Could not reach the provider.")) }
        }
    }

    fun setTarget(dialect: Dialect) = viewModelScope.launch { settingsRepo.setTarget(dialect) }
    fun setGender(gender: Gender) = viewModelScope.launch { settingsRepo.setGender(gender) }
    fun setRegister(register: Register) = viewModelScope.launch { settingsRepo.setRegister(register) }
    fun setDomain(domain: Domain) = viewModelScope.launch { settingsRepo.setDomain(domain) }
    fun setHarakat(value: Boolean) = viewModelScope.launch { settingsRepo.setHarakat(value) }
    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    fun setScope(scope: ScreenScope) = viewModelScope.launch { settingsRepo.setScreenScope(scope) }
    fun setOpacity(value: Float) = viewModelScope.launch { settingsRepo.setOverlayOpacity(value) }
    fun setTextSize(value: Int) = viewModelScope.launch { settingsRepo.setOverlayTextSize(value) }
    fun setBubble(value: Boolean) = viewModelScope.launch { settingsRepo.setBubble(value) }
    fun setMagicDot(value: Boolean) = viewModelScope.launch { settingsRepo.setMagicDot(value) }
    fun setAutoTranslate(value: Boolean) = viewModelScope.launch { settingsRepo.setAutoTranslate(value) }
    fun setAutoCopy(value: Boolean) = viewModelScope.launch { settingsRepo.setAutoCopy(value) }
    fun setSpeakOnTranslate(value: Boolean) = viewModelScope.launch { settingsRepo.setSpeakOnTranslate(value) }

    fun clearHistory() = viewModelScope.launch {
        translations.clearHistory()
        _ui.update { it.copy(message = "Translation history cleared.") }
    }

    fun resetCorrections() = viewModelScope.launch {
        translations.clearCorrections()
        _ui.update { it.copy(message = "Saved corrections cleared.") }
    }

    fun wipeKeys() = viewModelScope.launch {
        settingsRepo.clearAllKeys()
        _ui.update { it.copy(message = "All stored keys removed from this device.", keyStatus = null) }
    }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    fun glossaryStats(): Pair<Int, Int> = Glossary.size to Glossary.categories().size
}
