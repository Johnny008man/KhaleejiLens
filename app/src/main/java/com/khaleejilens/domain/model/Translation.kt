package com.khaleejilens.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class TranslationRequest(
    val text: String,
    val source: SourceLanguage = SourceLanguage.AUTO,
    val target: Dialect = Dialect.EMIRATI,
    val targetLanguage: Language? = null,
    val gender: Gender = Gender.MASCULINE,
    val register: Register = Register.CASUAL,
    val domain: Domain = Domain.GENERAL,
    val includeHarakat: Boolean = true,
) {
    val targetKey: String get() = targetLanguage?.key ?: target.id
}

@Serializable
data class WordBreakdown(
    val word: String,
    val arabizi: String = "",
    val meaning: String = "",
    val pos: String = "",
    val preposition: String? = null,
    val note: String? = null,
)

@Serializable
data class RegionalVariant(val dialect: String, val text: String)

@Serializable
data class FalseFriend(
    val word: String,
    val apparent: String,
    val actual: String,
    val dialect: String = "",
)

@Serializable
data class GrammarNote(val title: String, val detail: String)

@Serializable
data class TranslationResult(
    val sourceText: String,
    val targetDialect: String,
    val detectedScript: String = "unknown",
    val detectedSourceDialect: String? = null,
    val primary: String,
    val harakat: String? = null,
    val arabizi: String? = null,
    val msa: String? = null,
    val literal: String? = null,
    val confidence: String = "medium",
    val registerFit: String? = null,
    val words: List<WordBreakdown> = emptyList(),
    val regionalAlternatives: List<RegionalVariant> = emptyList(),
    val falseFriends: List<FalseFriend> = emptyList(),
    val grammarNotes: List<GrammarNote> = emptyList(),
    val medicalTerms: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val model: String? = null,
    val fromCache: Boolean = false,
    val elapsedMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
)

data class Correction(
    val id: Long = 0L,
    val requestText: String = "",
    val sourceText: String,
    val correctedText: String,
    val dialectId: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class GlossaryHit(
    val english: String,
    val arabic: String,
    val arabizi: String,
    val dialects: List<String>,
    val category: String,
    val note: String,
    val isFalseFriend: Boolean,
)

data class PipelineOutcome(
    val result: TranslationResult?,
    val error: String? = null,
    val scriptKind: String = "unknown",
    val glossarySize: Int = 0,
    val promptChars: Int = 0,
)
