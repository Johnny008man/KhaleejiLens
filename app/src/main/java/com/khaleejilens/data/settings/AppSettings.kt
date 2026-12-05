package com.khaleejilens.data.settings

import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.model.Gender
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Register
import com.khaleejilens.domain.model.SourceLanguage
import com.khaleejilens.data.provider.ProviderConfig
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.domain.engine.ChatMode
import com.khaleejilens.domain.engine.TranslationAccuracy

enum class ScreenScope(val id: String, val label: String) {
    FULL("full", "Whole screen"),
    REGION("region", "Choose an area"),
    AUTO("auto", "Auto (detect what changed)");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: REGION
    }
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class AppSettings(
    val targetDialect: Dialect = Dialect.EMIRATI,
    val targetLanguage: Language? = null,
    val sourceLanguage: SourceLanguage = SourceLanguage.AUTO,
    val gender: Gender = Gender.MASCULINE,
    val register: Register = Register.CASUAL,
    val domain: Domain = Domain.GENERAL,
    val includeHarakat: Boolean = true,
    /** Fast, balanced or most accurate: drives the request budget and the prompt packing. */
    val accuracy: TranslationAccuracy = TranslationAccuracy.BALANCED,
    val provider: ProviderKind = ProviderKind.ANTHROPIC,
    val model: String = "",
    val baseUrl: String = "",
    val hasKey: Boolean = false,
    /** Every company with a key already encrypted on this device, so switching keeps it. */
    val savedProviders: Set<ProviderKind> = emptySet(),
    val bubbleEnabled: Boolean = false,
    val magicDotEnabled: Boolean = false,
    val screenScope: ScreenScope = ScreenScope.REGION,
    val overlayOpacity: Float = 0.94f,
    val overlayTextSize: Int = 14,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val autoCopy: Boolean = false,
    val speakOnTranslate: Boolean = false,
    val onboardingDone: Boolean = false,
    val screenConsent: Boolean = false,
    /** Assistant, free chat or roleplay, and the character picked for roleplay. */
    val chatMode: ChatMode = ChatMode.ASSISTANT,
    val chatPersona: String = "friend",
    /** Reads every chat/roleplay answer aloud, so talking feels like a conversation. */
    val chatVoice: Boolean = true,
) {
    /** What the translator is writing into: a world language, otherwise the Gulf dialect. */
    val targetKey: String get() = targetLanguage?.key ?: targetDialect.id
    val targetLabel: String get() = targetLanguage?.labelEn ?: targetDialect.labelEn
    val targetNative: String get() = targetLanguage?.native ?: targetDialect.labelAr
    val targetFlag: String get() = targetLanguage?.flag ?: targetDialect.flag
    val targetIsArabic: Boolean get() = targetLanguage?.let { it.id == "ar" || it.rtl } ?: targetDialect.isArabic

    fun withDialect(dialect: Dialect): AppSettings = copy(targetDialect = dialect, targetLanguage = null)
    fun withLanguage(language: Language): AppSettings = copy(targetLanguage = language)

    /** Translation budget: [accuracy] decides temperature, token ceiling and prompt packing. */
    fun providerConfig(apiKey: String): ProviderConfig = ProviderConfig(
        kind = provider,
        apiKey = apiKey,
        baseUrl = baseUrl,
        model = model,
        temperature = accuracy.temperature,
        maxTokens = accuracy.maxTokens,
    )

    /** Chat is not affected by the translation accuracy setting: it keeps the roomy defaults. */
    fun chatConfig(apiKey: String): ProviderConfig = ProviderConfig(
        kind = provider,
        apiKey = apiKey,
        baseUrl = baseUrl,
        model = model,
    )
}
