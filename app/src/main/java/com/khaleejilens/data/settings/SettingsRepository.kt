package com.khaleejilens.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.khaleejilens.data.provider.ProviderKind
import dagger.hilt.android.qualifiers.ApplicationContext
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.engine.ChatMode
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.Register
import com.khaleejilens.domain.model.SourceLanguage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "khaleeji_settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vault: KeyVault,
) {
    private object Keys {
        val TARGET = stringPreferencesKey("target_dialect")
        val TARGET_LANG = stringPreferencesKey("target_language")
        val SOURCE = stringPreferencesKey("source_language")
        val GENDER = stringPreferencesKey("gender")
        val REGISTER = stringPreferencesKey("register")
        val DOMAIN = stringPreferencesKey("domain")
        val HARAKAT = booleanPreferencesKey("harakat")
        val PROVIDER = stringPreferencesKey("provider")
        /** Global model/endpoint written by builds before 1.0.6; moved into the selected provider once. */
        val LEGACY_MODEL = stringPreferencesKey("model")
        val LEGACY_BASE_URL = stringPreferencesKey("base_url")
        val TEMPERATURE = doublePreferencesKey("temperature")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
        val BUBBLE = booleanPreferencesKey("bubble_enabled")
        val MAGIC_DOT = booleanPreferencesKey("magic_dot_enabled")
        val SCOPE = stringPreferencesKey("screen_scope")
        val OPACITY = floatPreferencesKey("overlay_opacity")
        val TEXT_SIZE = intPreferencesKey("overlay_text_size")
        val THEME = stringPreferencesKey("theme_mode")
        val AUTO_TRANSLATE = booleanPreferencesKey("auto_translate")
        val AUTO_COPY = booleanPreferencesKey("auto_copy")
        val SPEAK = booleanPreferencesKey("speak_on_translate")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val CONSENT = booleanPreferencesKey("screen_consent")
        val CHAT = stringPreferencesKey("chat_transcript")
        val CHAT_MODE = stringPreferencesKey("chat_mode")
        val CHAT_PERSONA = stringPreferencesKey("chat_persona")
        val CHAT_VOICE = booleanPreferencesKey("chat_voice")
        fun key(kind: ProviderKind) = stringPreferencesKey(ProviderProfiles.keyName(kind))
        fun model(kind: ProviderKind) = stringPreferencesKey(ProviderProfiles.modelName(kind))
        fun baseUrl(kind: ProviderKind) = stringPreferencesKey(ProviderProfiles.baseUrlName(kind))
    }

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { migrateLegacyFields() }
    }

    /** Moves the pre-1.0.6 shared model/endpoint onto the provider that owned them, once. */
    private suspend fun migrateLegacyFields() {
        context.settingsStore.edit { prefs ->
            val legacyModel = prefs[Keys.LEGACY_MODEL].orEmpty()
            val legacyBase = prefs[Keys.LEGACY_BASE_URL].orEmpty()
            if (legacyModel.isBlank() && legacyBase.isBlank()) return@edit
            val kind = ProviderProfiles.legacyOwner(prefs[Keys.PROVIDER])
            if (legacyModel.isNotBlank() && prefs[Keys.model(kind)].isNullOrBlank()) {
                prefs[Keys.model(kind)] = legacyModel
            }
            if (legacyBase.isNotBlank() && prefs[Keys.baseUrl(kind)].isNullOrBlank()) {
                prefs[Keys.baseUrl(kind)] = legacyBase
            }
            prefs.remove(Keys.LEGACY_MODEL)
            prefs.remove(Keys.LEGACY_BASE_URL)
        }
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map { prefs ->
        val provider = ProviderKind.fromId(prefs[Keys.PROVIDER])
        AppSettings(
            targetDialect = Dialect.fromId(prefs[Keys.TARGET]),
            targetLanguage = Languages.fromId(prefs[Keys.TARGET_LANG]),
            sourceLanguage = SourceLanguage.fromId(prefs[Keys.SOURCE]),
            gender = Gender.fromId(prefs[Keys.GENDER]),
            register = Register.fromId(prefs[Keys.REGISTER]),
            domain = Domain.fromId(prefs[Keys.DOMAIN]),
            includeHarakat = prefs[Keys.HARAKAT] ?: true,
            provider = provider,
            model = ProviderProfiles.inherit(prefs[Keys.model(provider)], prefs[Keys.LEGACY_MODEL]),
            baseUrl = ProviderProfiles.inherit(prefs[Keys.baseUrl(provider)], prefs[Keys.LEGACY_BASE_URL]),
            temperature = prefs[Keys.TEMPERATURE] ?: 0.3,
            maxTokens = prefs[Keys.MAX_TOKENS] ?: 2048,
            hasKey = !prefs[Keys.key(provider)].isNullOrBlank(),
            savedProviders = ProviderKind.entries.filter { !prefs[Keys.key(it)].isNullOrBlank() }.toSet(),
            bubbleEnabled = prefs[Keys.BUBBLE] ?: false,
            magicDotEnabled = prefs[Keys.MAGIC_DOT] ?: false,
            screenScope = ScreenScope.fromId(prefs[Keys.SCOPE]),
            overlayOpacity = prefs[Keys.OPACITY] ?: 0.94f,
            overlayTextSize = prefs[Keys.TEXT_SIZE] ?: 14,
            themeMode = ThemeMode.fromId(prefs[Keys.THEME]),
            autoTranslate = prefs[Keys.AUTO_TRANSLATE] ?: true,
            autoCopy = prefs[Keys.AUTO_COPY] ?: false,
            speakOnTranslate = prefs[Keys.SPEAK] ?: false,
            onboardingDone = prefs[Keys.ONBOARDING] ?: false,
            screenConsent = prefs[Keys.CONSENT] ?: false,
            chatMode = ChatMode.fromId(prefs[Keys.CHAT_MODE]),
            chatPersona = prefs[Keys.CHAT_PERSONA] ?: "friend",
            chatVoice = prefs[Keys.CHAT_VOICE] ?: true,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTarget(value: Dialect) {
        context.settingsStore.edit { prefs ->
            prefs[Keys.TARGET] = value.id
            prefs.remove(Keys.TARGET_LANG)
        }
    }

    suspend fun setTargetLanguage(value: Language) = put(Keys.TARGET_LANG, value.id)
    suspend fun setSource(value: SourceLanguage) = put(Keys.SOURCE, value.id)

    /** Both halves of the direction in one write, so a swap is never half applied. */
    suspend fun setDirection(source: SourceLanguage, language: Language?, dialect: Dialect) {
        context.settingsStore.edit { prefs ->
            prefs[Keys.SOURCE] = source.id
            prefs[Keys.TARGET] = dialect.id
            if (language == null) prefs.remove(Keys.TARGET_LANG) else prefs[Keys.TARGET_LANG] = language.id
        }
    }
    suspend fun setGender(value: Gender) = put(Keys.GENDER, value.id)
    suspend fun setRegister(value: Register) = put(Keys.REGISTER, value.id)
    suspend fun setDomain(value: Domain) = put(Keys.DOMAIN, value.id)
    suspend fun setHarakat(value: Boolean) = put(Keys.HARAKAT, value)
    suspend fun setProvider(value: ProviderKind) = put(Keys.PROVIDER, value.id)

    /** The model belongs to one company; switching provider keeps the other companies' choices. */
    suspend fun setModel(value: String) = putForProvider(Keys::model, value)

    suspend fun setBaseUrl(value: String) = putForProvider(Keys::baseUrl, value)

    suspend fun setTemperature(value: Double) = put(Keys.TEMPERATURE, value)
    suspend fun setMaxTokens(value: Int) = put(Keys.MAX_TOKENS, value)
    suspend fun setBubble(value: Boolean) = put(Keys.BUBBLE, value)
    suspend fun setMagicDot(value: Boolean) = put(Keys.MAGIC_DOT, value)
    suspend fun setScreenScope(value: ScreenScope) = put(Keys.SCOPE, value.id)
    suspend fun setOverlayOpacity(value: Float) = put(Keys.OPACITY, value)
    suspend fun setOverlayTextSize(value: Int) = put(Keys.TEXT_SIZE, value)
    suspend fun setThemeMode(value: ThemeMode) = put(Keys.THEME, value.id)
    suspend fun setAutoTranslate(value: Boolean) = put(Keys.AUTO_TRANSLATE, value)
    suspend fun setAutoCopy(value: Boolean) = put(Keys.AUTO_COPY, value)
    suspend fun setSpeakOnTranslate(value: Boolean) = put(Keys.SPEAK, value)
    suspend fun setOnboardingDone(value: Boolean) = put(Keys.ONBOARDING, value)
    suspend fun setScreenConsent(value: Boolean) = put(Keys.CONSENT, value)
    suspend fun setChatMode(value: ChatMode) = put(Keys.CHAT_MODE, value.id)
    suspend fun setChatPersona(value: String) = put(Keys.CHAT_PERSONA, value)
    suspend fun setChatVoice(value: Boolean) = put(Keys.CHAT_VOICE, value)

    /** The chat transcript is one JSON string, so the settings flow never churns on it. */
    suspend fun chatTranscript(): String? = context.settingsStore.data.first()[Keys.CHAT]

    suspend fun saveChatTranscript(value: String) {
        context.settingsStore.edit { prefs ->
            if (value.isBlank()) prefs.remove(Keys.CHAT) else prefs[Keys.CHAT] = value
        }
    }

    suspend fun clearChatTranscript() {
        context.settingsStore.edit { prefs -> prefs.remove(Keys.CHAT) }
    }

    suspend fun saveKey(kind: ProviderKind, rawKey: String) {
        val trimmed = rawKey.trim()
        context.settingsStore.edit { prefs ->
            if (trimmed.isEmpty()) {
                prefs.remove(Keys.key(kind))
            } else {
                prefs[Keys.key(kind)] = vault.encrypt(trimmed)
            }
        }
    }

    suspend fun readKey(kind: ProviderKind? = null): String {
        val which = kind ?: current().provider
        val stored = context.settingsStore.data.first()[Keys.key(which)]
        return vault.decrypt(stored.orEmpty())
    }

    suspend fun hasKey(kind: ProviderKind): Boolean =
        !context.settingsStore.data.first()[Keys.key(kind)].isNullOrBlank()

    suspend fun clearAllKeys() {
        context.settingsStore.edit { prefs ->
            ProviderKind.entries.forEach { prefs.remove(Keys.key(it)) }
        }
        vault.wipe()
    }

    private suspend fun putForProvider(
        keyFor: (ProviderKind) -> Preferences.Key<String>,
        value: String,
    ) {
        val kind = current().provider
        putOrRemove(keyFor(kind), value)
    }

    private suspend fun putOrRemove(key: Preferences.Key<String>, value: String) {
        context.settingsStore.edit { prefs ->
            if (value.isBlank()) prefs.remove(key) else prefs[key] = value.trim()
        }
    }

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        context.settingsStore.edit { it[key] = value }
    }
}
