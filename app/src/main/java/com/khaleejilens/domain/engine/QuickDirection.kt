package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.SourceLanguage

/**
 * The pair the floating translator shows: what comes in, what comes out.
 *
 * It mirrors the Translate screen's pair (a [SourceLanguage] in, a world language or a Gulf
 * dialect out) without touching the app's settings flow, so the bubble can flip between
 * "language into dialect" and "dialect into language" by itself.
 */
data class QuickDirection(
    val source: SourceLanguage = SourceLanguage.AUTO,
    val language: Language? = null,
    val dialect: Dialect = Dialect.EMIRATI,
) {
    val targetKey: String get() = language?.key ?: dialect.id
    val targetLabel: String get() = language?.labelEn ?: dialect.labelEn
    val targetFlag: String get() = language?.flag ?: dialect.flag

    /** True when the text comes from a Gulf dialect, i.e. the "dialects to languages" half. */
    val sourceIsDialect: Boolean get() = source.kind == SourceLanguage.Kind.DIALECT

    fun from(value: SourceLanguage): QuickDirection = copy(source = value)

    fun from(value: Language): QuickDirection = copy(source = SourceLanguage.of(value))

    fun from(value: Dialect): QuickDirection = copy(source = SourceLanguage.of(value))

    fun toward(value: Language): QuickDirection = copy(language = value)

    fun toward(value: Dialect): QuickDirection = copy(dialect = value, language = null)

    /**
     * Flip the pair: the target becomes the source and the old source becomes the target, so a
     * dialect target with a language source turns into that language target with the dialect as
     * source, and the next tap flips it back.
     *
     * Auto-detect and Arabizi are not translation targets. Auto lands on the language the typed
     * text is actually in; Arabizi is Arabic written in Latin letters, so it lands on Arabic.
     */
    fun swapped(textIsArabic: Boolean = false): QuickDirection {
        val newSource = language?.let { SourceLanguage.of(it) } ?: SourceLanguage.of(dialect)
        val flipped = when (source.kind) {
            SourceLanguage.Kind.LANGUAGE -> Languages.fromId(source.id)?.let { copy(language = it) }
                ?: copy(language = textLanguage(textIsArabic))
            SourceLanguage.Kind.DIALECT -> copy(
                dialect = Dialect.fromId(source.id.removePrefix("d:")),
                language = null,
            )
            SourceLanguage.Kind.ARABIZI -> copy(language = Languages.arabic)
            SourceLanguage.Kind.AUTO -> copy(language = textLanguage(textIsArabic))
        }
        return flipped.copy(source = newSource)
    }

    private fun textLanguage(textIsArabic: Boolean): Language =
        if (textIsArabic) Languages.arabic else Languages.fromId("en") ?: Languages.arabic

    companion object {
        fun of(source: SourceLanguage, language: Language?, dialect: Dialect): QuickDirection =
            QuickDirection(source = source, language = language, dialect = dialect)
    }
}
