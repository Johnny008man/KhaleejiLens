package com.khaleejilens.ui.camera

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.repository.TranslationRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.ScreenScope
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.ScriptDetector
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.ocr.OcrEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CameraUiState(
    val settings: AppSettings = AppSettings(),
    val loading: Boolean = false,
    val pairs: List<Pair<String, String>> = emptyList(),
    val error: String? = null,
    val reading: String = "",
    val hasKey: Boolean = false,
    val lastCaptureAt: Long = 0L,
)

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository,
    private val translations: TranslationRepository,
    private val ocr: OcrEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(CameraUiState())
    val state: StateFlow<CameraUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                _state.update { it.copy(settings = settings, hasKey = settings.hasKey) }
            }
        }
    }

    fun analyze(bitmap: Bitmap, forceArabic: Boolean) {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val page = ocr.recognize(bitmap, forceArabic)
                val target = _state.value.settings.targetDialect
                val lines = page.lines
                    .map { it.text }
                    .filter { it.count { c -> c.isLetter() } >= 2 }
                    .distinct()
                    .take(30)
                if (lines.isEmpty()) {
                    _state.update {
                        it.copy(
                            loading = false,
                            pairs = emptyList(),
                            error = when {
                                page.arabicUnsupported && lines.isEmpty() ->
                                    "ML Kit Text Recognition has no Arabic model, so Arabic text can't be read from the camera. Type or paste the Arabic instead."
                                forceArabic ->
                                    "No text was found in the frame. Arabic-script OCR is not supported by ML Kit; try Latin text or type it instead."
                                else -> "No text was found in the frame. Move closer and try again."
                            },
                        )
                    }
                    return@launch
                }
                val key = settingsRepo.readKey(_state.value.settings.provider)
                if (key.isBlank()) {
                    _state.update {
                        it.copy(
                            loading = false,
                            reading = lines.joinToString("\n"),
                            error = "Add your API key in Settings to translate what the camera sees.",
                        )
                    }
                    return@launch
                }
                val result = translations.translateLines(lines, target.id, _state.value.settings.providerConfig(key))
                val pairs = lines.mapIndexedNotNull { index, line -> result[index + 1]?.let { line to it } }
                _state.update {
                    it.copy(
                        loading = false,
                        reading = lines.joinToString("\n"),
                        pairs = pairs,
                        error = if (pairs.isEmpty()) "The model returned no translations for this frame." else null,
                        lastCaptureAt = System.currentTimeMillis(),
                    )
                }
            } catch (e: ProviderException) {
                _state.update { it.copy(loading = false, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(loading = false, error = e.message ?: "Could not translate this frame.") }
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun setTarget(dialect: Dialect) = viewModelScope.launch {
        settingsRepo.setTarget(dialect)
        _state.update { it.copy(pairs = emptyList()) }
    }

    fun setScreenScope(scope: ScreenScope) = viewModelScope.launch { settingsRepo.setScreenScope(scope) }

    fun clear() = _state.update { it.copy(pairs = emptyList(), error = null, reading = "") }

    fun reportCameraError(message: String?) {
        _state.update { it.copy(error = message ?: "Camera capture failed.") }
    }

    fun swapLanguage() = viewModelScope.launch {
        val current = _state.value.settings.targetDialect
        settingsRepo.setTarget(if (current == Dialect.ENGLISH) Dialect.EMIRATI else Dialect.ENGLISH)
        _state.update { it.copy(pairs = emptyList()) }
    }

    fun sourceScriptLabel(): String {
        val target = _state.value.settings.targetDialect
        return if (target.isArabic) "Arabic text → ${target.labelEn}" else "Text → English"
    }

    fun hasArabic(text: String): Boolean = ScriptDetector.hasArabic(text)
}
