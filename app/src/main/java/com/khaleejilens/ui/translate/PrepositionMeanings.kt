package com.khaleejilens.ui.translate

/**
 * Supplies an English meaning when the model returns a bare preposition in
 * [com.khaleejilens.domain.model.WordBreakdown.preposition], so the word ledger
 * shows "takes في = in / about" instead of only the Arabic word.
 */
object PrepositionMeanings {
    private val MEANINGS = mapOf(
        "في" to "in / about",
        "من" to "from / than",
        "على" to "on / upon / must",
        "علي" to "on me / I must",
        "عليك" to "on you / you must",
        "عليه" to "on him / he must",
        "عليها" to "on her / she must",
        "علينا" to "on us / we must",
        "عليهم" to "on them / they must",
        "إلى" to "to / towards",
        "الى" to "to / towards",
        "إلي" to "to me",
        "إليك" to "to you",
        "إليه" to "to him / to it",
        "إليها" to "to her / to it",
        "عن" to "about / away from",
        "مع" to "with",
        "معي" to "with me",
        "معك" to "with you",
        "معه" to "with him / with it",
        "معها" to "with her / with it",
        "معنا" to "with us",
        "معهم" to "with them",
        "بـ" to "with / by / in",
        "ب" to "with / by / in",
        "به" to "with it / by it",
        "بيه" to "with it / by it",
        "بها" to "with it / by it",
        "بك" to "with you / by you",
        "بي" to "with me / by me",
        "بنا" to "with us / by us",
        "لـ" to "for / to / belonging to",
        "ل" to "for / to / belonging to",
        "له" to "to him / for him",
        "لها" to "to her / for her",
        "لك" to "to you / for you",
        "لي" to "to me / for me",
        "لنا" to "to us / for us",
        "لهم" to "to them / for them",
        "كـ" to "like / as",
        "ك" to "like / as",
        "بين" to "between",
        "تحت" to "under / below",
        "فوق" to "above / over",
        "أمام" to "in front of",
        "قدام" to "in front of",
        "ورا" to "behind",
        "وراء" to "behind",
        "خلف" to "behind",
        "حول" to "around / about",
        "عند" to "at / with (have)",
        "عندي" to "I have / at my place",
        "عندك" to "you have / at your place",
        "عنده" to "he has / at his place",
        "عندها" to "she has / at her place",
        "عندنا" to "we have",
        "عندهم" to "they have",
        "لدى" to "at / with (have)",
        "بدون" to "without",
        "منذ" to "since",
        "حتى" to "until / up to",
        "لحد" to "until / up to",
        "خلال" to "during",
        "بعد" to "after",
        "قبل" to "before",
        "ضد" to "against",
        "عشان" to "for / because of",
        "منشان" to "for / because of",
        "علشان" to "so that / in order to",
        "علىشان" to "so that / in order to",
        "فيه" to "in it / there is",
        "فيها" to "in it / there is",
        "فيهم" to "in them",
        "فيك" to "in you",
        "فيني" to "in me",
        "منه" to "from him / from it",
        "منها" to "from her / from it",
        "منهم" to "from them",
        "منك" to "from you",
        "مني" to "from me",
        "منا" to "from us",
    )

    fun withMeaning(prep: String): String {
        val trimmed = prep.trim()
        if (trimmed.isEmpty()) return trimmed
        if (trimmed.contains('=') || trimmed.contains('(')) return trimmed
        val bare = buildString {
            trimmed.forEach { c ->
                val code = c.code
                if (code !in 0x064B..0x0652 && code != 0x0640) append(c)
            }
        }
        val meaning = MEANINGS[bare] ?: return trimmed
        return "$trimmed = $meaning"
    }
}
