package com.khaleejilens.domain.model

enum class GulfRegion(val labelEn: String, val labelAr: String) {
    SAUDI("Saudi Arabia", "السعودية"),
    UAE("United Arab Emirates", "الإمارات"),
    KUWAIT("Kuwait", "الكويت"),
    QATAR("Qatar", "قطر"),
    BAHRAIN("Bahrain", "البحرين"),
    OMAN("Oman", "عُمان"),
    NEUTRAL("Neutral", "محايد"),
}

/**
 * Target and source varieties. [summary], [markers], [grammar] and [arabizi] are fed verbatim
 * into the engine prompt, so they are written for a model, not for display.
 */
enum class Dialect(
    val id: String,
    val labelEn: String,
    val labelAr: String,
    val region: GulfRegion,
    val flag: String,
    val summary: String,
    val markers: String,
    val grammar: String,
    val arabizi: String,
) {
    NAJDI(
        id = "najdi",
        labelEn = "Najdi",
        labelAr = "نجدي",
        region = GulfRegion.SAUDI,
        flag = "🇸🇦",
        summary = "Central Saudi urban dialect of Riyadh and Qassim; the prestige variety of the capital.",
        markers = "وش (wesh) what, ليش why, الحين / هالحين now, مرّة (marra) very, وشلون how, كذا (kitha) like this, أبشر at once, حيل (heel) very in Qassim, عقب (3agub) after, دوك take it, إيه yes, أجل then/of course.",
        grammar = "أبي (abi) and أبغى for I want; future with ب (barooh); progressive with قاعد/جالس + verb; negation ما + verb (ما رحت); قد (gid) for already (قد رحت); plural in -ين for adjectives.",
        arabizi = "qaf stays q; ث usually th or t; وش، مرّة، عقب، حيل.",
    ),
    HEJAZI(
        id = "hejazi",
        labelEn = "Hijazi",
        labelAr = "حجازي",
        region = GulfRegion.SAUDI,
        flag = "🇸🇦",
        summary = "Urban dialect of Jeddah, Mecca and Medina; warmer and closer to Egyptian/Levantine media Arabic than Najdi.",
        markers = "إيش (aysh) what, دحين (dahheen) now, أبغى I want, فين where, كيف how, ليش why, كويس (kwayyis) good, زي (zayy) like, عشان because, خلاص done, مرّة very, حلو nice.",
        grammar = "أبغى + noun or verb; بـ future prefix (بروح); progressive بـ... (بأكل); negation ما... (ما رحت) and ما...ش in a few fixed forms; pronouns هُوَّ، هِيَّ; = 'دحين' is the Hejazi present-time adverb.",
        arabizi = "qaf often g (قال→gal); 'aysh', 'dahheen', 'abgha', 'kwayyis', 'zayy'.",
    ),
    SHARQIYA(
        id = "sharqiya",
        labelEn = "Eastern (Sharqiya)",
        labelAr = "شرقي",
        region = GulfRegion.SAUDI,
        flag = "🇸🇦",
        summary = "Eastern Province Saudi (Dammam, Khobar, Al-Ahsa): Kuwaiti/Bahraini-leaning coast plus Hasawi inland speech.",
        markers = "شنو (shnu) what, شلون how, وين where, وايد / واجد very, أبي I want, ماكو there is none, أكو there is, صج really, چاي tea, عقب after, توه just now.",
        grammar = "Shared Gulf grammar: بـ future, plural -ين, ماكو/أكو existential pair, negation ما + verb; Hasawi keeps Bahrani vowel shifts.",
        arabizi = "ch for ك, g for ق; 'shnu', 'wayed', 'wajid', 'maku'.",
    ),
    JANUBI(
        id = "janubi",
        labelEn = "Southern (Jazan/Asir)",
        labelAr = "جنوبي",
        region = GulfRegion.SAUDI,
        flag = "🇸🇦",
        summary = "South-west mountain and coastal speech (Jazan, Asir, Bisha); Yemeni-adjacent vocabulary and melody.",
        markers = "إيش (aysh) what, وين where, كيف how, ذا this, بغى want, عسى perhaps, هيا go on, شوف look.",
        grammar = "Yemeni-leaning negation and pronouns; strong regional intonation; some valleys keep -ش forms. Prefer widely understood southern forms over village-specific ones.",
        arabizi = "qaf often g; 'aysh', 'wain', 'bagha'.",
    ),
    EMIRATI(
        id = "emirati",
        labelEn = "Emirati",
        labelAr = "إماراتي",
        region = GulfRegion.UAE,
        flag = "🇦🇪",
        summary = "Urban Emirati of Dubai, Abu Dhabi and Sharjah; the everyday register of the UAE coast.",
        markers = "شو (shu) what, ليش why, كيف how, وين where, وايد (wayed) very, أبغي / أبا I want, عسب / عشان because, يوم when, الحين now, بس but/enough, زين good, كشخة stylish, ياهل child, ريال man.",
        grammar = "بـ future prefix; progressive قاعد + verb; plural -ين; gendered second person أنت/أنتي/انتو; diminutives such as شويّة.",
        arabizi = "ق → g; ج → y in some words (ريال); 'shu', 'wayed', '3asb', 'yalla'.",
    ),
    EMIRATI_BEDOUIN(
        id = "emirati_bedouin",
        labelEn = "Emirati Bedouin",
        labelAr = "إماراتي بدوي",
        region = GulfRegion.UAE,
        flag = "🇦🇪",
        summary = "Bedouin-leaning Emirati of Al Ain and the Western Region; tribal vocabulary and heavier ق→گ, ك→چ.",
        markers = "شو what, وايد / واجد very, هاي this, ريال man, ياهل child, عيوز old woman, حياك welcome, طاري mention.",
        grammar = "Same Gulf skeleton as urban Emirati, but retains Bedouin plural patterns and tribal idiom; more ق→گ and ك→چ.",
        arabizi = "g for ق, ch for ك; 'wayed', 'wajid', 'hay'.",
    ),
    KUWAITI(
        id = "kuwaiti",
        labelEn = "Kuwaiti",
        labelAr = "كويتي",
        region = GulfRegion.KUWAIT,
        flag = "🇰🇼",
        summary = "Kuwait City urban dialect: fast, humorous, heavy Persian/English loanwords, the best-documented Gulf variety.",
        markers = "شنو (shnu) what, شلون (shloon) how, ليش why, وين where, وايد (wayed) very, أبي I want, ماكو there is none, أكو there is, چاي tea, دق علي call me, دز send, قوة hi/bye on the phone, عاد emphasis, صج really.",
        grammar = "ك → چ in many words (چلب، چاي); ق → گ; negation ما...; plural -ين; diminutive فعيلي; the particle عاد for insistence.",
        arabizi = "ch for ك, g for ق; 'shnu', 'shloon', 'wayed', 'maku', 'aku'.",
    ),
    QATARI(
        id = "qatari",
        labelEn = "Qatari",
        labelAr = "قطري",
        region = GulfRegion.QATAR,
        flag = "🇶🇦",
        summary = "Doha and the towns: Kuwaiti-adjacent coast with a Bedouin inland substrate.",
        markers = "شنو what, شلون how, وين where, وايد very, أبي I want, عاد emphasis, زين good, الحين now, ماكو none, أكو there is.",
        grammar = "Gulf grammar with Bedouin agreement patterns; ق → گ, ك → چ in many words; plural -ين.",
        arabizi = "g for ق, ch for ك; 'shnu', 'wayed'.",
    ),
    BAHRAINI(
        id = "bahraini",
        labelEn = "Bahraini (urban)",
        labelAr = "بحريني",
        region = GulfRegion.BAHRAIN,
        flag = "🇧🇭",
        summary = "Urban Sunni Bahraini of Manama and Muharraq; close to Kuwaiti and Eastern Saudi.",
        markers = "شنو what, شلون how, وين where, وايد very, أبي I want, صج (sij) really, چذي (chithi) like this, ماكو none, أكو there is, توه just now.",
        grammar = "Gulf skeleton; ك → چ, ق → گ; existential أكو/ماكو; plural -ين; light Persian loans.",
        arabizi = "ch for ك, g for ق; 'sij', 'chithi', 'wayed'.",
    ),
    BAHRANI(
        id = "bahrani",
        labelEn = "Bahrani",
        labelAr = "بحراني",
        region = GulfRegion.BAHRAIN,
        flag = "🇧🇭",
        summary = "Bahrani (Shia village) speech of Bahrain: older Gulf layer with Classical-preserving features.",
        markers = "شنو what, شلون how, وين where, وايد very, صج really, هاي this, توه just now, عقب after, ماكو none, أكو there is.",
        grammar = "Keeps some Classical consonants and vowel shifts; existential أكو/ماكو; participle-based progressives; distinct plural melody.",
        arabizi = "ch for ك, g for ق; 'sij', 'wayed'.",
    ),
    OMANI(
        id = "omani",
        labelEn = "Omani (coastal)",
        labelAr = "عماني",
        region = GulfRegion.OMAN,
        flag = "🇴🇲",
        summary = "Muscat and the Batinah coast: slower, softer Gulf speech with Omani-specific particles.",
        markers = "شو / موه what, ليش why, كيف how, وين where, وايد very, أريد I want, تو (taw) now/anymore, غاوي (ghawi) nice, حبوب friendly, تراه indeed, عاد emphasis.",
        grammar = "تو for now and 'no longer'; أريد rather than أبي; plural -ين; qaf often preserved as ق; progressive قاعد + verb.",
        arabizi = "q often q; 'shu', 'taw', 'ghawi'.",
    ),
    DHOFARI(
        id = "dhofari",
        labelEn = "Dhofari",
        labelAr = "ظفاري",
        region = GulfRegion.OMAN,
        flag = "🇴🇲",
        summary = "Dhofar (Salalah) and the far south: Yemeni-adjacent Arabic over a Shehri/Jibbali substrate.",
        markers = "هيش (haysh) what, وين where, كيف how, بغيت I want, ذا this, وايد very, عاد emphasis.",
        grammar = "Yemeni-style negation and pronouns; Shehri/Jibbali lexicon in local life; prefer widely understood southern forms when unsure.",
        arabizi = "qaf often g; 'haysh', 'bghayt'.",
    ),
    MSA(
        id = "msa",
        labelEn = "Modern Standard Arabic",
        labelAr = "عربي فصيح",
        region = GulfRegion.NEUTRAL,
        flag = "📜",
        summary = "Formal written Arabic of news, documents and official speech.",
        markers = "Full case endings optional in speech; connectors ثم، لكن، حيث، إذ; use إعراب when requested.",
        grammar = "MSA grammar: إنّ وأخواتها, الإضافة, verb-subject agreement, no dialectal particles.",
        arabizi = "Not applicable.",
    ),
    ENGLISH(
        id = "english",
        labelEn = "English",
        labelAr = "إنجليزي",
        region = GulfRegion.NEUTRAL,
        flag = "🌐",
        summary = "Natural modern English (neutral US/UK).",
        markers = "Idiomatic, not literal.",
        grammar = "Standard English grammar; keep the speaker's register.",
        arabizi = "Not applicable.",
    );

    val isArabic: Boolean get() = this != ENGLISH
    val isRtl: Boolean get() = this != ENGLISH

    companion object {
        fun fromId(id: String?): Dialect = entries.firstOrNull { it.id == id } ?: EMIRATI
        val arabicTargets: List<Dialect> get() = entries.filter { it.isArabic }

        /** The twelve Gulf varieties the picker offers. MSA and English live under world languages. */
        val gulf: List<Dialect> get() = entries.filter { it.region != GulfRegion.NEUTRAL }
        fun byRegion(): List<Pair<GulfRegion, List<Dialect>>> =
            GulfRegion.entries.map { region -> region to gulf.filter { it.region == region } }
                .filter { it.second.isNotEmpty() }
    }
}

enum class Gender(val id: String, val label: String) {
    MASCULINE("masculine", "Male speaker"),
    FEMININE("feminine", "Female speaker");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: MASCULINE
    }
}

enum class Register(val id: String, val label: String) {
    CASUAL("casual", "Casual"),
    POLITE("polite", "Polite"),
    FORMAL("formal", "Formal");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: CASUAL
    }
}

enum class Domain(val id: String, val label: String) {
    GENERAL("general", "Everyday"),
    SOCIAL("social", "Social"),
    GAMING("gaming", "Gaming"),
    BUSINESS("business", "Business"),
    TRAVEL("travel", "Travel"),
    MEDICAL("medical", "Medical"),
    EDUCATION("education", "Study");

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: GENERAL
    }
}
