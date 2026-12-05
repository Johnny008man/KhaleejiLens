package com.khaleejilens.ui.translate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.glossary.Glossary
import com.khaleejilens.data.provider.ProviderConfig
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.repository.TranslationRepository
import com.khaleejilens.data.repository.WordbookRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.ScriptDetector
import com.khaleejilens.domain.engine.ScriptKind
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.Register
import com.khaleejilens.domain.model.SourceLanguage
import com.khaleejilens.domain.model.TranslationRequest
import com.khaleejilens.domain.model.TranslationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TranslateUiState(
    val input: String = "",
    val settings: AppSettings = AppSettings(),
    val scriptKind: ScriptKind = ScriptKind.EMPTY,
    val isLoading: Boolean = false,
    val result: TranslationResult? = null,
    val error: String? = null,
    val needsKey: Boolean = false,
    val showWordBreakdown: Boolean = true,
    val savedWords: Set<String> = emptySet(),
    val toast: String? = null,
    val expandedDialectPicker: Boolean = false,
    val correctionMode: Boolean = false,
    val correctionDraft: String = "",
    val suggestions: List<String> = emptyList(),
)

@HiltViewModel
class TranslateViewModel @Inject constructor(
    private val translations: TranslationRepository,
    private val words: WordbookRepository,
    private val settingsRepo: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TranslateUiState())
    val state: StateFlow<TranslateUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var autosaveJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _state.update { it.copy(settings = settings) }
                if (!settings.hasKey) _state.update { it.copy(needsKey = true) }
            }
        }
        viewModelScope.launch {
            words.words.collect { list ->
                _state.update { it.copy(savedWords = list.map { w -> w.arabic }.toSet()) }
            }
        }
    }

    fun onInputChanged(value: String) {
        val profile = ScriptDetector.detect(value)
        _state.update {
            it.copy(
                input = value,
                scriptKind = profile.kind,
                error = null,
                suggestions = if (profile.kind == ScriptKind.EMPTY) emptyList() else it.suggestions,
            )
        }
    }

    fun setTarget(dialect: Dialect) {
        viewModelScope.launch {
            settingsRepo.setTarget(dialect)
            val current = _state.value.input
            if (current.isNotBlank() && _state.value.result != null) translate()
        }
    }

    fun setTargetLanguage(language: Language) {
        viewModelScope.launch {
            settingsRepo.setTargetLanguage(language)
            if (_state.value.input.isNotBlank() && _state.value.result != null) translate()
        }
    }

    fun setGender(gender: Gender) = viewModelScope.launch {
        settingsRepo.setGender(gender)
        if (_state.value.result != null) translate()
    }

    fun setRegister(register: Register) = viewModelScope.launch {
        settingsRepo.setRegister(register)
        if (_state.value.result != null) translate()
    }

    fun setDomain(domain: Domain) = viewModelScope.launch {
        settingsRepo.setDomain(domain)
        if (_state.value.result != null) translate()
    }

    fun setSource(source: SourceLanguage) = viewModelScope.launch { settingsRepo.setSource(source) }

    /**
     * Flip the pair: the target becomes the source, and the old source becomes the target — so a
     * Gulf dialect target with a language source turns into that language target with the dialect
     * as source, and the arrow flips back on the next tap.
     *
     * Auto-detect and Arabizi are not translation targets, so when one of them was the source the
     * new target falls back to the language the typed text is actually in.
     */
    fun swapDirection() {
        viewModelScope.launch {
            val snapshot = _state.value
            val current = snapshot.settings
            val newSource = current.targetLanguage?.let { SourceLanguage.of(it) }
                ?: SourceLanguage.of(current.targetDialect)
            val oldSource = current.sourceLanguage
            val flipped = when (oldSource.kind) {
                SourceLanguage.Kind.LANGUAGE -> Languages.fromId(oldSource.id)
                    ?.let { current.withLanguage(it) }
                    ?: current.withLanguage(scriptLanguage(snapshot.scriptKind))
                SourceLanguage.Kind.DIALECT -> current.withDialect(
                    Dialect.fromId(oldSource.id.removePrefix("d:")),
                )
                else -> current.withLanguage(scriptLanguage(snapshot.scriptKind))
            }
            val next = flipped.copy(sourceLanguage = newSource)
            _state.update { it.copy(settings = next) }
            settingsRepo.setDirection(newSource, next.targetLanguage, next.targetDialect)
            if (snapshot.input.isNotBlank() && snapshot.result != null) translate()
        }
    }

    private fun scriptLanguage(script: ScriptKind): Language =
        if (script == ScriptKind.ARABIC || script == ScriptKind.ARABIC_LATIN) {
            Languages.arabic
        } else {
            Languages.fromId("en") ?: Languages.arabic
        }

    fun onPaste(text: String) {
        onInputChanged(text)
        translate()
    }

    fun clear() {
        job?.cancel()
        _state.update { it.copy(input = "", result = null, error = null, scriptKind = ScriptKind.EMPTY, correctionMode = false) }
    }

    fun toggleWordBreakdown() = _state.update { it.copy(showWordBreakdown = !it.showWordBreakdown) }

    fun dismissToast() = _state.update { it.copy(toast = null) }

    fun translate(manual: Boolean = false) {
        val snapshot = _state.value
        val text = snapshot.input.trim()
        if (text.isEmpty()) {
            _state.update { it.copy(error = "Type or paste something to translate.") }
            return
        }
        job?.cancel()
        job = viewModelScope.launch {
            val settings = snapshot.settings
            if (!settings.hasKey) {
                _state.update { it.copy(needsKey = true, error = "Add your API key in Settings. KhaleejiLens is bring-your-own-key: your key stays on this device, encrypted.") }
                return@launch
            }
            _state.update { it.copy(isLoading = true, error = null, needsKey = false) }
            val glossaryId = settings.targetLanguage?.let { Dialect.MSA.id } ?: settings.targetDialect.id
            val apiKey = settingsRepo.readKey(settings.provider)
            val config = settings.providerConfig(apiKey)
            val request = TranslationRequest(
                text = text,
                source = settings.sourceLanguage,
                target = settings.targetDialect,
                targetLanguage = settings.targetLanguage,
                gender = settings.gender,
                register = settings.register,
                domain = settings.domain,
                includeHarakat = settings.includeHarakat,
                accuracy = settings.accuracy,
            )
            try {
                val result = translations.translate(
                    request = request,
                    glossary = Glossary.forText(text, glossaryId),
                    corrections = translations.correctionsFor(glossaryId),
                    config = config,
                )
                val notice = if (manual) {
                    repeatNotice(snapshot.result?.primary, result.primary, result.elapsedMs)
                } else {
                    null
                }
                _state.update {
                    it.copy(
                        result = result,
                        isLoading = false,
                        error = null,
                        toast = notice ?: it.toast,
                    )
                }
                if (settings.speakOnTranslate) speak(result.primary)
                if (settings.autoCopy) copyToClipboard(result.primary)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: ProviderException) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = e.message,
                        needsKey = e.isAuth,
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = e.message ?: "Translation failed. Check your connection and try again.") }
            }
        }
    }

    fun saveWord(word: String, meaning: String, arabizi: String, note: String = "") {
        viewModelScope.launch {
            val dialect = _state.value.settings.targetDialect
            words.save(english = meaning, arabic = word, arabizi = arabizi, dialectId = _state.value.settings.targetKey, note = note)
            _state.update { it.copy(toast = "Saved “$word” to your wordbook") }
        }
    }

    fun saveCurrentResult() {
        val result = _state.value.result ?: return
        viewModelScope.launch {
            words.save(
                english = result.sourceText.take(120),
                arabic = result.primary,
                arabizi = result.arabizi.orEmpty(),
                dialectId = _state.value.settings.targetKey,
                note = result.grammarNotes.firstOrNull()?.detail.orEmpty(),
                example = result.literal.orEmpty(),
            )
            _state.update { it.copy(toast = "Added to your wordbook") }
        }
    }

    fun startCorrection() {
        val result = _state.value.result ?: return
        _state.update { it.copy(correctionMode = true, correctionDraft = result.primary) }
    }

    fun setCorrectionDraft(text: String) = _state.update { it.copy(correctionDraft = text) }

    fun cancelCorrection() = _state.update { it.copy(correctionMode = false, correctionDraft = "") }

    fun submitCorrection(note: String = "") {
        val snapshot = _state.value
        val result = snapshot.result ?: return
        val corrected = snapshot.correctionDraft.trim()
        if (corrected.isBlank()) return
        viewModelScope.launch {
            translations.saveCorrection(
                requestText = snapshot.input.trim(),
                sourceText = result.primary,
                correctedText = corrected,
                dialectId = snapshot.settings.targetKey,
                note = note,
            )
            _state.update {
                it.copy(
                    correctionMode = false,
                    correctionDraft = "",
                    result = result.copy(primary = corrected, fromCache = false),
                    toast = "Correction saved. KhaleejiLens will remember it for this dialect.",
                )
            }
        }
    }

    fun retry() = translate(manual = true)

    private var speakImpl: ((String) -> Unit)? = null
    private var copyImpl: ((String) -> Unit)? = null

    fun bindPlatform(speak: (String) -> Unit, copy: (String) -> Unit) {
        speakImpl = speak
        copyImpl = copy
    }

    private fun speak(text: String) {
        speakImpl?.invoke(text)
    }

    private fun copyToClipboard(text: String) {
        copyImpl?.invoke(text)
    }
}

/**
 * A press that returns the same wording still ran a fresh request; name how long it took so the
 * result is visibly new instead of looking like nothing happened.
 */
internal fun repeatNotice(previous: String?, fresh: String, elapsedMs: Long): String? {
    if (previous == null || previous != fresh) return null
    val seconds = elapsedMs / 1000.0
    return "Translated again in ${String.format(java.util.Locale.US, "%.1f", seconds)}s"
}
