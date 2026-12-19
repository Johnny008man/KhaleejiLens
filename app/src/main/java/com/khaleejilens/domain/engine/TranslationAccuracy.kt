package com.khaleejilens.domain.engine

import kotlinx.serialization.Serializable

/**
 * How much work one translation costs. The choice is not cosmetic: it sets the request budget
 * ([temperature], [maxTokens]), appends a rule to the system prompt, and [ACCURATE] runs a second
 * review pass over the first answer before it is shown.
 */
@Serializable
enum class TranslationAccuracy(
    val id: String,
    val label: String,
    val note: String,
    val temperature: Double,
    val maxTokens: Int,
) {
    FAST(
        id = "fast",
        label = "Fast",
        note = "One compact pass, at most 3 words and 2 alternatives. Cheapest and quickest.",
        temperature = 0.20,
        maxTokens = 900,
    ),
    BALANCED(
        id = "balanced",
        label = "Balanced",
        note = "One full pass with 4 to 6 alternatives and the full word breakdown. The default.",
        temperature = 0.30,
        maxTokens = 2048,
    ),
    ACCURATE(
        id = "accurate",
        label = "Most accurate",
        note = "A full answer, then a second pass checks agreement, particles and dialect before you see it. Slowest, most tokens.",
        temperature = 0.15,
        maxTokens = 4096,
    ),
    ;

    /** [ACCURATE] asks the provider for a second, reviewing answer. */
    val reviewsAnswer: Boolean get() = this == ACCURATE

    /** Appended to the end of the translation system prompt, so every provider sees it. */
    val promptRule: String
        get() = when (this) {
            FAST ->
                "TOKEN BUDGET — FAST: answer in one compact pass. Return \"primary\", \"harakat\", \"arabizi\", " +
                    "\"confidence\" and \"registerFit\"; keep \"words\" to at most 3 entries and \"alternatives\" to at most 2. " +
                    "Leave \"regionalAlternatives\", \"replies\", \"falseFriends\" and \"grammarNotes\" empty."
            BALANCED -> ""
            ACCURATE ->
                "TOKEN BUDGET — MOST ACCURATE: work in full. Break down every word, including prepositions with their " +
                    "English meanings, give 4 to 6 alternatives covering the tiers, regional alternatives for other Gulf " +
                    "varieties, false friends and grammar notes. Before answering, re-check gender and number agreement, " +
                    "the right preposition and its meaning, and that no MSA or Egyptian form slipped into the dialect line."
        }

    companion object {
        fun fromId(id: String?): TranslationAccuracy = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}
