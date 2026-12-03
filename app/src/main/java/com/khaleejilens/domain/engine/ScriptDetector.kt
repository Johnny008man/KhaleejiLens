package com.khaleejilens.domain.engine

import java.text.Normalizer

enum class ScriptKind(val id: String, val label: String) {
    EMPTY("empty", "Empty"),
    ARABIC("arabic", "Arabic script"),
    ARABIC_LATIN("mixed", "Arabic + Latin"),
    ARABIZI("arabizi", "Arabizi (Latin)"),
    LATIN("latin", "Latin"),
}

data class ArabiziToken(val latin: String, val arabic: String, val confident: Boolean)

data class ScriptProfile(
    val kind: ScriptKind,
    val arabicChars: Int,
    val latinChars: Int,
    val arabiziHits: List<ArabiziToken>,
    val normalizedArabic: String,
    val tokens: List<String>,
    val isLikelyCodeSwitched: Boolean,
)

/**
 * Detects script and transliterated Arabic (arabizi) before any model call, so the
 * engine can pass explicit hints instead of guessing. Pure Kotlin: unit-testable on the JVM.
 */
object ScriptDetector {

    private val ARABIC_RANGES = listOf(
        0x0600..0x06FF,
        0x0750..0x077F,
        0x08A0..0x08FF,
        0xFB50..0xFDFF,
        0xFE70..0xFEFF,
    )

    private val DIACRITICS = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val NON_WORD = Regex("[^\\p{L}\\p{N}\\u0600-\\u06FF]+")

    /** Arabizi spellings that are unambiguous enough to expand into Arabic hints. */
    private val ARABIZI_LEXICON: Map<String, String> = mapOf(
        "wayed" to "وايد", "wayd" to "وايد", "wajid" to "واجد", "wajed" to "واجد",
        "marra" to "مرّة", "mara" to "مرة", "shnu" to "شنو", "shno" to "شنو",
        "shu" to "شو", "shoo" to "شو", "wesh" to "وش", "waish" to "وش",
        "aysh" to "إيش", "esh" to "إيش", "haysh" to "هيش", "moo" to "مو",
        "lesh" to "ليش", "laysh" to "ليش", "wen" to "وين", "wain" to "وين",
        "fen" to "فين", "kef" to "كيف", "kaif" to "كيف", "shloon" to "شلون",
        "shlon" to "شلون", "kayf" to "كيف", "halheen" to "هالحين",
        "alheen" to "الحين", "dahheen" to "دحين", "taw" to "تو",
        "zain" to "زين", "zayn" to "زين", "kwayyis" to "كويس", "kwayyes" to "كويس",
        "abgha" to "أبغى", "abghi" to "أبغي", "abi" to "أبي", "aba" to "أبا",
        "yalla" to "يلا", "khalas" to "خلاص", "khalas" to "خلاص", "wallah" to "والله",
        "inshallah" to "إن شاء الله", "mashallah" to "ما شاء الله",
        "habibi" to "حبيبي", "habibti" to "حبيبتي", "akhi" to "أخي",
        "sij" to "صج", "sidg" to "صدق", "sach" to "صدق",
        "maku" to "ماكو", "aku" to "أكو", "ako" to "أكو",
        "3agub" to "عقب", "agub" to "عقب", "ba3ad" to "بعد", "baad" to "بعد",
        "shway" to "شوي", "shwaya" to "شويّة", "ta3al" to "تعال", "taal" to "تعال",
        "rooh" to "روح", "ruh" to "روح", "yalla" to "يلا", "yalah" to "يلا",
        "3atni" to "عطني", "atni" to "عطني", "hat" to "هات", "hati" to "هاتي",
        "jeeb" to "جيب", "jib" to "جيب", "khuth" to "خذ", "khudh" to "خذ",
        "shoof" to "شوف", "shuf" to "شوف", "isma3" to "اسمع", "isma" to "اسمع",
        "achchi" to "احچي", "ahchi" to "احچي", "tikalam" to "تكلم",
        "tamam" to "تمام", "mabrook" to "مبروك", "mabrouk" to "مبروك",
        "yaani" to "يعني", "yani" to "يعني", "3adi" to "عادي", "adi" to "عادي",
        "3azeema" to "عزيمة", "azima" to "عزيمة", "3irs" to "عرس", "irs" to "عرس",
        "dukkan" to "دكان", "dukan" to "دكان", "bkam" to "بكم", "bikam" to "بكم",
        "ghali" to "غالي", "rakhees" to "رخيص", "rakhis" to "رخيص",
        "hilo" to "حلو", "hilu" to "حلو", "ta3ban" to "تعبان", "taban" to "تعبان",
        "yoo3an" to "يوعان", "yoo3aan" to "يوعان", "3atshan" to "عطشان",
        "mabsoot" to "مبسوط", "mabsut" to "مبسوط", "za3lan" to "زعلان",
        "khayef" to "خايف", "khayif" to "خايف", "yimkin" to "يمكن", "yemkin" to "يمكن",
        "bajir" to "باجر", "bukra" to "بكرة", "bukrah" to "بكرة",
        "ams" to "أمس", "alyom" to "اليوم", "alyoum" to "اليوم",
        "hala" to "هلا", "marhaba" to "مرحبا", "ahlan" to "أهلاً",
        "shlonak" to "شلونك", "shlonik" to "شلونج", "kefak" to "كيفك",
        "kefik" to "كيفج", "weshfih" to "وش فيه", "shfih" to "شفي",
        "3afya" to "عافية", "afya" to "عافية", "mashkoor" to "مشكور",
        "tsharrafna" to "تشرفنا", "hayyak" to "حياك", "faz3a" to "فزعة",
        "dawam" to "دوام", "shughl" to "شغل", "shugl" to "شغل",
        "floos" to "فلوس", "flus" to "فلوس", "bezat" to "بيزات",
        "sayyara" to "سيارة", "sayara" to "سيارة", "mawter" to "موتر",
        "mkayyif" to "مكيف", "mkayif" to "مكيف", "sikka" to "سكة",
        "dreesha" to "دريشة", "drishta" to "دريشة", "na3al" to "نعال",
        "kundara" to "كندرة", "shanTa" to "شنطة", "shanta" to "شنطة",
        "yideed" to "يديد", "yided" to "يديد", "3ateej" to "عتيج",
        "wisikh" to "وسخ", "wisekh" to "وسخ", "matroos" to "متروس",
        "fadhi" to "فاضي", "fadi" to "فاضي", "barra" to "برا",
        "brooHi" to "بروحي", "broohi" to "بروحي", "laHali" to "لحالي",
        "wara" to "ورا", "guddam" to "قدام", "giddam" to "قدام",
        "yanb" to "جنب", "janb" to "جنب", "yam" to "يم",
        "dawwir" to "دور", "dawer" to "دور", "liga" to "لقى", "laga" to "لقى",
        "dhae" to "ضاع", "daa3" to "ضاع", "nseet" to "نسيت",
        "ista3jil" to "استعجل", "istagil" to "استعجل", "intibih" to "انتبه",
        "deerbalak" to "دير بالك", "badri" to "بدري", "3aad" to "عاد",
        "sawa" to "سوا", "wala" to "ولا", "bas" to "بس", "bass" to "بس",
    )

    private val ARABIZI_MARKERS = listOf(
        "3", "7", "9", "5", "6", "8", "2", "4",
        "th", "kh", "gh", "sh", "dh", "'",
    )

    fun detect(text: String): ScriptProfile {
        val trimmed = text.trim()
        val arabicChars = trimmed.count { isArabicChar(it) }
        val latinChars = trimmed.count { it.isLetter() && it.code < 0x0590 }
        val tokens = tokenize(trimmed)
        val hits = tokens.mapNotNull { token ->
            val key = token.lowercase()
            val arabic = ARABIZI_LEXICON[key] ?: arabiziByPattern(key)
            arabic?.let { ArabiziToken(token, it, ARABIZI_LEXICON.containsKey(key)) }
        }
        val digitMarkers = trimmed.count { it in '2'..'9' }
        val lexHits = tokens.count { ARABIZI_LEXICON.containsKey(it.lowercase()) }

        val kind = when {
            trimmed.isBlank() -> ScriptKind.EMPTY
            arabicChars == 0 && latinChars == 0 -> ScriptKind.EMPTY
            arabicChars > 0 && latinChars > 0 -> ScriptKind.ARABIC_LATIN
            arabicChars > 0 -> ScriptKind.ARABIC
            latinChars > 0 && (lexHits >= 1 || digitMarkers >= 2) && latinChars < 120 -> ScriptKind.ARABIZI
            else -> ScriptKind.LATIN
        }

        val codeSwitched = arabicChars > 0 && latinChars > 0 &&
            (latinChars * 100 / (arabicChars + latinChars)) in 15..85

        return ScriptProfile(
            kind = kind,
            arabicChars = arabicChars,
            latinChars = latinChars,
            arabiziHits = hits,
            normalizedArabic = normalizeArabic(trimmed),
            tokens = tokens,
            isLikelyCodeSwitched = codeSwitched,
        )
    }

    fun normalizeArabic(text: String): String {
        val stripped = DIACRITICS.replace(text, "")
        val unified = buildString(stripped.length) {
            for (ch in stripped) {
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                    'ى' -> append('ي')
                    'ة' -> append('ه')
                    'ؤ' -> append('و')
                    'ئ' -> append('ي')
                    'گ' -> append('ك')
                    'چ' -> append('ك')
                    'پ' -> append('ب')
                    'ڤ' -> append('ف')
                    else -> append(ch)
                }
            }
        }
        return Normalizer.normalize(unified, Normalizer.Form.NFKC).trim()
    }

    fun tokenize(text: String): List<String> =
        text.split(NON_WORD).map { it.trim() }.filter { it.isNotEmpty() }

    fun isArabicChar(ch: Char): Boolean = ARABIC_RANGES.any { ch.code in it }

    fun hasArabic(text: String): Boolean = text.any { isArabicChar(it) }

    /** Rough arabizi → Arabic guess for words not in the lexicon (digit letters only). */
    private fun arabiziByPattern(word: String): String? {
        if (word.length < 2) return null
        val hasDigit = word.any { it in '2'..'9' }
        if (!hasDigit) return null
        val sb = StringBuilder()
        var i = 0
        while (i < word.length) {
            val ch = word[i]
            when {
                ch == '3' -> sb.append('ع')
                ch == '7' -> sb.append('ح')
                ch == '5' -> sb.append('خ')
                ch == '6' -> sb.append('ط')
                ch == '8' -> sb.append('ق')
                ch == '9' -> sb.append('ص')
                ch == '2' -> sb.append('ء')
                ch == '4' -> sb.append('ذ')
                ch.isLetter() -> sb.append(ch)
                else -> sb.append(ch)
            }
            i++
        }
        return sb.toString().takeIf { hasArabic(it) }
    }

    fun arabiziHintLine(profile: ScriptProfile): String {
        if (profile.arabiziHits.isEmpty()) return ""
        return profile.arabiziHits.take(24).joinToString("; ") { "${it.latin} → ${it.arabic}" }
    }

    fun looksLikeArabizi(text: String): Boolean = detect(text).kind == ScriptKind.ARABIZI
}
