package com.khaleejilens.domain.model

import kotlinx.serialization.Serializable

/**
 * One world language as a translation source or target.
 *
 * [hint] is fed to the model, so it carries what actually changes the output: the script, the
 * direction, and the register convention the language insists on.
 */
@Serializable
data class Language(
    val id: String,
    val labelEn: String,
    val native: String,
    val flag: String,
    val hint: String,
    val rtl: Boolean = false,
) {
    val key: String get() = "l:$id"
}

object Languages {

    val arabic = Language(
        id = "ar",
        labelEn = "Standard Arabic",
        native = "العربية الفصحى",
        flag = "🇸🇦",
        hint = "Modern Standard Arabic in Arabic script; formal register, full case endings only when asked.",
        rtl = true,
    )

    private val catalog = listOf(
        arabic,
        Language("en", "English", "English", "🇺🇸", "Natural modern English (neutral US/UK); idiomatic, not literal."),
        Language("es", "Spanish", "Español", "🇪🇸", "Castilian-leaning neutral Spanish; 'tú' for casual, 'usted' for formal, Latin-American vocabulary where it is the safer choice."),
        Language("fr", "French", "Français", "🇫🇷", "Standard French; 'tu' for casual, 'vous' for polite and formal; keep accents."),
        Language("de", "German", "Deutsch", "🇩🇪", "Standard German; 'du' for casual, 'Sie' for polite; keep noun capitalisation."),
        Language("it", "Italian", "Italiano", "🇮🇹", "Standard Italian; 'tu' for casual, 'Lei' for formal."),
        Language("pt", "Portuguese", "Português", "🇵🇹", "Neutral Portuguese; prefer Brazilian vocabulary unless European usage is clearly meant."),
        Language("ru", "Russian", "Русский", "🇷🇺", "Cyrillic; 'ты' for casual, 'вы' for polite; keep case endings correct."),
        Language("zh", "Chinese (Simplified)", "简体中文", "🇨🇳", "Mandarin in Simplified characters; no pinyin in the main line, keep measure words natural."),
        Language("zh-TW", "Chinese (Traditional)", "繁體中文", "🇹🇼", "Mandarin in Traditional characters; Taiwan usage."),
        Language("yue", "Cantonese", "廣東話", "🇭🇰", "Written Cantonese in Traditional characters; colloquial particles 嘅, 咗, 唔 where natural."),
        Language("ja", "Japanese", "日本語", "🇯🇵", "Standard polite Japanese (です/ます) unless casual is requested; kanji + kana, never romaji in the main line."),
        Language("ko", "Korean", "한국어", "🇰🇷", "Hangul; 해요체 for polite, 해체 only for close casual speech; keep honorifics."),
        Language("hi", "Hindi", "हिन्दी", "🇮🇳", "Devanagari; everyday Hindustani register; आप for polite, तुम/तू only when casual."),
        Language("ur", "Urdu", "اردو", "🇵🇰", "Nastaliq in Arabic script, right to left; آپ for polite; Perso-Arabic vocabulary over Hindi cognates."),
        Language("bn", "Bengali", "বাংলা", "🇧🇩", "Bengali script; চলিত register; আপনি for polite."),
        Language("pa", "Punjabi", "ਪੰਜਾਬੀ", "🇮🇳", "Gurmukhi script (Indian Punjabi); ਤੁਸੀਂ for polite."),
        Language("gu", "Gujarati", "ગુજરાતી", "🇮🇳", "Gujarati script; everyday register."),
        Language("mr", "Marathi", "मराठी", "🇮🇳", "Devanagari; आपण/तुम्ही usage kept natural."),
        Language("ta", "Tamil", "தமிழ்", "🇮🇳", "Tamil script; spoken register unless formal is requested."),
        Language("te", "Telugu", "తెలుగు", "🇮🇳", "Telugu script; respectful మీరు for polite."),
        Language("kn", "Kannada", "ಕನ್ನಡ", "🇮🇳", "Kannada script; ನೀವು for polite."),
        Language("ml", "Malayalam", "മലയാളം", "🇮🇳", "Malayalam script; നിങ്ങൾ for polite."),
        Language("or", "Odia", "ଓଡ଼ିଆ", "🇮🇳", "Odia script; everyday register."),
        Language("as", "Assamese", "অসমীয়া", "🇮🇳", "Assamese script; everyday register."),
        Language("ne", "Nepali", "नेपाली", "🇳🇵", "Devanagari; तपाईं for polite."),
        Language("si", "Sinhala", "සිංහල", "🇱🇰", "Sinhala script; ඔබ for polite."),
        Language("sd", "Sindhi", "سنڌي", "🇵🇰", "Arabic script, right to left; Sindhi vocabulary.", rtl = true),
        Language("tr", "Turkish", "Türkçe", "🇹🇷", "Latin script with Turkish diacritics; sen for casual, siz for polite; vowel harmony must hold."),
        Language("az", "Azerbaijani", "Azərbaycan dili", "🇦🇿", "Latin script; standard Baku register."),
        Language("fa", "Persian", "فارسی", "🇮🇷", "Perso-Arabic script, right to left; formal written Persian; colloquial only when casual is requested.", rtl = true),
        Language("ps", "Pashto", "پښتو", "🇦🇫", "Arabic script, right to left; Pashto vocabulary, not Persian.", rtl = true),
        Language("ku", "Kurdish (Kurmanji)", "Kurdî", "🇮🇶", "Latin script Kurmanji; Bakur standard."),
        Language("ckb", "Kurdish (Sorani)", "کوردی", "🇮🇶", "Arabic script Sorani, right to left.", rtl = true),
        Language("he", "Hebrew", "עברית", "🇮🇱", "Hebrew script, right to left; modern Israeli register.", rtl = true),
        Language("hy", "Armenian", "Հայերեն", "🇦🇲", "Armenian script; Eastern Armenian."),
        Language("ka", "Georgian", "ქართული", "🇬🇪", "Georgian script (Mkhedruli); standard register."),
        Language("el", "Greek", "Ελληνικά", "🇬🇷", "Greek script; standard modern Greek; εσύ/εσείς kept per register."),
        Language("bg", "Bulgarian", "Български", "🇧🇬", "Cyrillic; definite article suffixed to the noun."),
        Language("sr", "Serbian", "Српски", "🇷🇸", "Cyrillic; Ekavian standard."),
        Language("hr", "Croatian", "Hrvatski", "🇭🇷", "Latin script; standard Croatian."),
        Language("bs", "Bosnian", "Bosanski", "🇧🇦", "Latin script; standard Bosnian."),
        Language("sl", "Slovenian", "Slovenščina", "🇸🇮", "Latin script; dual number must be respected."),
        Language("mk", "Macedonian", "Македонски", "🇲🇰", "Cyrillic; standard register."),
        Language("sq", "Albanian", "Shqip", "🇦🇱", "Latin script; Tosk standard."),
        Language("ro", "Romanian", "Română", "🇷🇴", "Latin script with ș and ț; standard register."),
        Language("hu", "Hungarian", "Magyar", "🇭🇺", "Latin script; formal Ön for polite, te for casual."),
        Language("pl", "Polish", "Polski", "🇵🇱", "Latin script with diacritics; pan/pani for polite."),
        Language("cs", "Czech", "Čeština", "🇨🇿", "Latin script; vykání for polite."),
        Language("sk", "Slovak", "Slovenčina", "🇸🇰", "Latin script; formal vy for polite."),
        Language("uk", "Ukrainian", "Українська", "🇺🇦", "Cyrillic; standard Ukrainian, not Russian."),
        Language("be", "Belarusian", "Беларуская", "🇧🇾", "Cyrillic; standard Belarusian."),
        Language("lt", "Lithuanian", "Lietuvių", "🇱🇹", "Latin script; standard register."),
        Language("lv", "Latvian", "Latviešu", "🇱🇻", "Latin script; standard register."),
        Language("et", "Estonian", "Eesti", "🇪🇪", "Latin script; standard register."),
        Language("fi", "Finnish", "Suomi", "🇫🇮", "Latin script; teitittely only when formal is requested."),
        Language("sv", "Swedish", "Svenska", "🇸🇪", "Latin script; du is standard even politely."),
        Language("no", "Norwegian", "Norsk", "🇳🇴", "Latin script; Bokmål unless Nynorsk is requested."),
        Language("da", "Danish", "Dansk", "🇩🇰", "Latin script; du is standard."),
        Language("is", "Icelandic", "Íslenska", "🇮🇸", "Latin script; keep case endings and þ/ð."),
        Language("fo", "Faroese", "Føroyskt", "🇫🇴", "Latin script; standard register."),
        Language("nl", "Dutch", "Nederlands", "🇳🇱", "Latin script; je for casual, u for polite."),
        Language("fy", "Frisian", "Frysk", "🇳🇱", "Latin script; standard West Frisian."),
        Language("lb", "Luxembourgish", "Lëtzebuergesch", "🇱🇺", "Latin script; standard register."),
        Language("de-CH", "Swiss German", "Schweizerdeutsch", "🇨🇭", "Written in standard German with Swiss vocabulary (-ss, no ß); dialect only when asked."),
        Language("rm", "Romansh", "Rumantsch", "🇨🇭", "Latin script; Rumantsch Grischun standard."),
        Language("ga", "Irish", "Gaeilge", "🇮🇪", "Latin script with síneadh fada; standard Caighdeán."),
        Language("gd", "Scottish Gaelic", "Gàidhlig", "🇬🇧", "Latin script; standard register."),
        Language("cy", "Welsh", "Cymraeg", "🇬🇧", "Latin script; standard register."),
        Language("br", "Breton", "Brezhoneg", "🇫🇷", "Latin script; standard register."),
        Language("eu", "Basque", "Euskara", "🇪🇸", "Latin script; Batua standard."),
        Language("ca", "Catalan", "Català", "🇪🇸", "Latin script; Central Catalan standard."),
        Language("gl", "Galician", "Galego", "🇪🇸", "Latin script; standard Galician, not Castilian."),
        Language("oc", "Occitan", "Occitan", "🇫🇷", "Latin script; Lengadocian standard."),
        Language("mt", "Maltese", "Malti", "🇲🇹", "Latin script; Semitic grammar with English loanwords kept as used."),
        Language("la", "Latin", "Latina", "🏛️", "Classical Latin; full case system; use the vocative where it applies."),
        Language("eo", "Esperanto", "Esperanto", "🌐", "Standard Esperanto; -n accusative and agreement kept correct."),
        Language("id", "Indonesian", "Bahasa Indonesia", "🇮🇩", "Standard Indonesian; formal written register unless casual is requested."),
        Language("ms", "Malay", "Bahasa Melayu", "🇲🇾", "Standard Malay (Malaysia); formal register by default."),
        Language("jv", "Javanese", "Basa Jawa", "🇮🇩", "Javanese script or Latin; ngoko/krama chosen by register."),
        Language("su", "Sundanese", "Basa Sunda", "🇮🇩", "Latin script; lemes for polite."),
        Language("tl", "Filipino", "Filipino", "🇵🇭", "Standard Filipino; po/opo kept for polite."),
        Language("ceb", "Cebuano", "Cebuano", "🇵🇭", "Cebuano/Bisaya; everyday register."),
        Language("vi", "Vietnamese", "Tiếng Việt", "🇻🇳", "Latin script with full tone marks; anh/chi/em chosen by relationship."),
        Language("th", "Thai", "ไทย", "🇹🇭", "Thai script; ครับ/ค่ะ particles kept for politeness."),
        Language("lo", "Lao", "ລາວ", "🇱🇦", "Lao script; polite particles kept."),
        Language("km", "Khmer", "ខ្មែរ", "🇰🇭", "Khmer script; polite register."),
        Language("my", "Burmese", "မြန်မာ", "🇲🇲", "Myanmar script; polite particles kept."),
        Language("bo", "Tibetan", "བོད་སྐད", "🇨🇳", "Tibetan script; standard Lhasa register."),
        Language("dz", "Dzongkha", "རྫོང་ཁ", "🇧🇹", "Tibetan script; standard register."),
        Language("ug", "Uyghur", "ئۇيغۇرچە", "🇨🇳", "Arabic script, right to left; Uyghur vocabulary.", rtl = true),
        Language("kk", "Kazakh", "Қазақ тілі", "🇰🇿", "Cyrillic (Kazakhstan standard); Kazakh vocabulary, not Russian."),
        Language("ky", "Kyrgyz", "Кыргызча", "🇰🇬", "Cyrillic; standard register."),
        Language("uz", "Uzbek", "Oʻzbekcha", "🇺🇿", "Latin script (Uzbekistan standard); standard register."),
        Language("tg", "Tajik", "Тоҷикӣ", "🇹🇯", "Cyrillic; standard register."),
        Language("tk", "Turkmen", "Türkmençe", "🇹🇲", "Latin script; standard register."),
        Language("mn", "Mongolian", "Монгол хэл", "🇲🇳", "Cyrillic; standard Khalkha."),
        Language("am", "Amharic", "አማርኛ", "🇪🇹", "Ethiopic script; respectful እርስዎ for polite."),
        Language("ti", "Tigrinya", "ትግርኛ", "🇪🇷", "Ethiopic script; standard register."),
        Language("so", "Somali", "Soomaali", "🇸🇴", "Latin script; standard register."),
        Language("sw", "Swahili", "Kiswahili", "🇰🇪", "Standard Kiswahili; -ni plural and polite forms kept."),
        Language("ha", "Hausa", "Hausa", "🇳🇬", "Latin script (Boko); standard Kano register."),
        Language("yo", "Yoruba", "Yorùbá", "🇳🇬", "Latin script with tone marks and subdots; tones must be marked."),
        Language("ig", "Igbo", "Igbo", "🇳🇬", "Latin script with dotted vowels and tones; standard register."),
        Language("zu", "Zulu", "isiZulu", "🇿🇦", "Latin script; nouns keep their class prefixes."),
        Language("xh", "Xhosa", "isiXhosa", "🇿🇦", "Latin script; click consonants kept."),
        Language("af", "Afrikaans", "Afrikaans", "🇿🇦", "Latin script; standard register."),
        Language("st", "Sesotho", "Sesotho", "🇱🇸", "Latin script; standard register."),
        Language("tn", "Setswana", "Setswana", "🇧🇼", "Latin script; standard register."),
        Language("sn", "Shona", "chiShona", "🇿🇼", "Latin script; standard register."),
        Language("ny", "Chichewa", "Chichewa", "🇲🇼", "Latin script; standard register."),
        Language("rw", "Kinyarwanda", "Ikinyarwanda", "🇷🇼", "Latin script; standard register."),
        Language("mg", "Malagasy", "Malagasy", "🇲🇬", "Latin script; standard register."),
        Language("wo", "Wolof", "Wolof", "🇸🇳", "Latin script; everyday register."),
        Language("ff", "Fulfulde", "Fulfulde", "🇬🇳", "Latin script; standard register."),
        Language("zgh", "Tamazight", "ⵜⴰⵎⴰⵣⵉⵖⵜ", "🇲🇦", "Tifinagh preferred, Latin fallback; standard Amazigh."),
        Language("ht", "Haitian Creole", "Kreyòl ayisyen", "🇭🇹", "Latin script; standard orthography."),
        Language("qu", "Quechua", "Runasimi", "🇵🇪", "Latin script; Southern Quechua standard."),
        Language("ay", "Aymara", "Aymar aru", "🇧🇴", "Latin script; standard register."),
        Language("gn", "Guarani", "Avañe'ẽ", "🇵🇾", "Latin script with nasal marks; standard register."),
        Language("nah", "Nahuatl", "Nāhuatl", "🇲🇽", "Latin script; Huasteca standard."),
        Language("yua", "Yucatec Maya", "Maayaʼ tʼaan", "🇲🇽", "Latin script; glottal apostrophes kept."),
        Language("haw", "Hawaiian", "ʻŌlelo Hawaiʻi", "🇺🇸", "Latin script; ʻokina and kahakō kept."),
        Language("mi", "Māori", "Te Reo Māori", "🇳🇿", "Latin script; macrons kept."),
        Language("sm", "Samoan", "Gagana Sāmoa", "🇼🇸", "Latin script; formal register."),
        Language("to", "Tongan", "Lea faka-Tonga", "🇹🇴", "Latin script; formal register."),
        Language("fj", "Fijian", "Vosa Vakaviti", "🇫🇯", "Latin script; Bauan standard."),
        Language("tet", "Tetum", "Tetun", "🇹🇱", "Latin script; Tetun Dili standard."),
        Language("hmn", "Hmong", "Hmoob", "🇱🇦", "Latin script (RPA); tones marked by final consonants."),
        Language("sa", "Sanskrit", "संस्कृतम्", "🇮🇳", "Devanagari; classical register, full sandhi where it is natural."),
    )

    val all: List<Language> = catalog.distinctBy { it.id }

    fun fromId(id: String?): Language? = all.firstOrNull { it.id == id }
}

/**
 * What the user is translating from: auto-detect, a world language, or a Gulf dialect.
 * [id] is what gets stored in DataStore, so the three kinds can never collide.
 */
@Serializable
data class SourceLanguage(
    val id: String,
    val label: String,
    val flag: String = "🌐",
    val kind: Kind = Kind.LANGUAGE,
) {
    enum class Kind { AUTO, LANGUAGE, DIALECT, ARABIZI }

    val isAuto: Boolean get() = kind == Kind.AUTO

    companion object {
        val AUTO = SourceLanguage("auto", "Auto-detect", "🌐", Kind.AUTO)
        val ARABIZI = SourceLanguage("arabizi", "Arabizi", "🔤", Kind.ARABIZI)

        fun of(language: Language) = SourceLanguage(language.id, language.labelEn, language.flag)

        fun of(dialect: Dialect) = SourceLanguage("d:${dialect.id}", dialect.labelEn, dialect.flag, Kind.DIALECT)

        fun fromId(id: String?): SourceLanguage = when {
            id.isNullOrBlank() || id == "auto" -> AUTO
            id == "arabizi" -> ARABIZI
            id.startsWith("d:") -> of(Dialect.fromId(id.removePrefix("d:")))
            // Values written by earlier builds.
            id == "english" -> of(Languages.fromId("en") ?: Languages.arabic)
            id == "arabic" || id == "msa" -> of(Languages.arabic)
            else -> Languages.fromId(id)?.let(::of) ?: AUTO
        }
    }
}
