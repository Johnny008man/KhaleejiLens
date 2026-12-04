package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.Dialect

/** One line the guide can say aloud: the Arabic form, how it sounds, and what it means. */
data class GuidePhrase(
    val arabic: String,
    val arabizi: String,
    val english: String,
)

/**
 * A hand-written welcome for one variety: the greeting a local would use, the reply that keeps
 * the conversation going, a handful of phrases and the things a visitor gets wrong first.
 */
data class DialectGuide(
    val dialect: Dialect,
    val country: String,
    val greeting: GuidePhrase,
    val reply: GuidePhrase,
    val phrases: List<GuidePhrase>,
    val tips: List<String>,
) {
    /** The BCP-47 tag handed to the device voice; Android falls back to plain `ar` when it lacks the country. */
    val voiceTag: String
        get() = when (dialect) {
            Dialect.ENGLISH -> "en-US"
            Dialect.MSA -> "ar"
            Dialect.EMIRATI, Dialect.EMIRATI_BEDOUIN -> "ar-AE"
            Dialect.KUWAITI -> "ar-KW"
            Dialect.QATARI -> "ar-QA"
            Dialect.BAHRAINI, Dialect.BAHRANI -> "ar-BH"
            Dialect.OMANI, Dialect.DHOFARI -> "ar-OM"
            Dialect.NAJDI, Dialect.HEJAZI, Dialect.SHARQIYA, Dialect.JANUBI -> "ar-SA"
        }

    /** What the phone says when the dialect is picked: the hello, then one line to answer with. */
    fun spokenSample(): String = listOf(greeting.arabic, reply.arabic).joinToString("، ")

    /** The question the chat sends when the user taps "ask the AI about it". */
    fun question(): String = buildString {
        append("Teach me ${dialect.labelEn} Arabic for $country. ")
        append("Start with the greeting someone would actually use, the reply I should give, ")
        append("then three things I should know about how people there really speak ")
        append("(pronunciation, words to avoid, formality). ")
        append("Give each Arabic line with arabizi and a short English meaning.")
    }
}

object DialectGuides {

    fun of(dialect: Dialect): DialectGuide = GUIDES[dialect] ?: GUIDES.getValue(Dialect.EMIRATI)

    private val GUIDES: Map<Dialect, DialectGuide> = listOf(
        DialectGuide(
            dialect = Dialect.NAJDI,
            country = "Saudi Arabia",
            greeting = GuidePhrase("هلا والله", "hala wallah", "Hi there — a warm welcome"),
            reply = GuidePhrase("هلا بك زود", "hala bik zood", "Welcome to you too"),
            phrases = listOf(
                GuidePhrase("وش أخبارك؟", "wesh akhbarak?", "How are you?"),
                GuidePhrase("أبشر", "abshir", "Consider it done"),
                GuidePhrase("الحين", "al-heen", "Now"),
                GuidePhrase("مرّة حلو", "marra hilo", "Really nice"),
            ),
            tips = listOf(
                "Riyadh keeps the qaf closer to a plain q than the Gulf coast does, so قلم sounds firmer than in Dubai.",
                "أبشر is the fastest yes in Saudi: say it the moment someone asks you for something.",
                "Use الحين for \"now\". الآن is understood, but it sounds like a news bulletin.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.HEJAZI,
            country = "Saudi Arabia — Jeddah, Mecca, Medina",
            greeting = GuidePhrase("السلام عليكم", "as-salamu alaykum", "Peace be upon you"),
            reply = GuidePhrase("وعليكم السلام", "wa alaykum as-salam", "And peace be upon you too"),
            phrases = listOf(
                GuidePhrase("إيش تبغى؟", "aysh tibgha?", "What do you want?"),
                GuidePhrase("دحين", "dahheen", "Now"),
                GuidePhrase("كويس", "kwayyis", "Good"),
                GuidePhrase("زي كذا", "zayy kitha", "Like this"),
                GuidePhrase("خلاص", "khalas", "Done / that's enough"),
            ),
            tips = listOf(
                "Jeddah and Mecca soften the qaf towards g: قال comes out closer to \"gal\".",
                "دحين is the Hejazi \"now\"; أبغى is \"I want\" and خلاص ends a discussion politely.",
                "Hejazi borrows heavily from Egyptian and Levantine media, so other Arabs follow it easily.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.SHARQIYA,
            country = "Saudi Arabia — Dammam, Khobar, Al-Ahsa",
            greeting = GuidePhrase("هلا والله", "hala wallah", "Hi there"),
            reply = GuidePhrase("هلا بك", "hala bik", "Welcome"),
            phrases = listOf(
                GuidePhrase("شنو تبي؟", "shnu tibbi?", "What do you want?"),
                GuidePhrase("وين رايح؟", "wain rayih?", "Where are you going?"),
                GuidePhrase("وايد زين", "wayed zain", "Very good"),
                GuidePhrase("ماكو شي", "maku shay", "There is nothing"),
                GuidePhrase("چاي", "chai", "Tea"),
            ),
            tips = listOf(
                "On the Eastern coast ك often turns into چ (ch): چاي for tea, چلب for dog.",
                "أكو and ماكو are \"there is\" and \"there is not\" — you hear them in almost every sentence.",
                "Dammam and Khobar sound Kuwaiti; Al-Ahsa inland keeps its own Hasawi vowels.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.JANUBI,
            country = "Saudi Arabia — Jazan, Asir",
            greeting = GuidePhrase("السلام عليكم", "as-salamu alaykum", "Peace be upon you"),
            reply = GuidePhrase("وعليكم السلام", "wa alaykum as-salam", "And peace be upon you too"),
            phrases = listOf(
                GuidePhrase("إيش ذا؟", "aysh dha?", "What is this?"),
                GuidePhrase("وين بتروح؟", "wain bitrooh?", "Where are you going?"),
                GuidePhrase("عساك بخير", "asak bikhair", "I hope you are well"),
                GuidePhrase("شوف", "shuf", "Look"),
            ),
            tips = listOf(
                "Jazan and Asir share words and melody with Yemen next door; the intonation rises at the end of a sentence.",
                "إيش for \"what\" and وين for \"where\" work across the whole south.",
                "Villages differ a lot: copy the town forms from Jazan city or Abha, not one mountain hamlet.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.EMIRATI,
            country = "United Arab Emirates",
            greeting = GuidePhrase("شحالك؟", "shhalak?", "How are you? (to a man)"),
            reply = GuidePhrase("بخير، الحمد لله", "bkhair, alhamdulillah", "Fine, thank God"),
            phrases = listOf(
                GuidePhrase("شو تسوي؟", "shu tsawwi?", "What are you doing?"),
                GuidePhrase("وايد زين", "wayed zain", "Very good"),
                GuidePhrase("أبغي", "abghi", "I want"),
                GuidePhrase("عسب", "3asb", "Because"),
                GuidePhrase("ياهل", "yahil", "Child"),
                GuidePhrase("كشخة", "kashkha", "Stylish"),
            ),
            tips = listOf(
                "Say شحالج (shhalj) to a woman, شحالك to a man, شحالكم to a group — the ending carries who you mean.",
                "ق is usually a hard g in Dubai and Abu Dhabi: قلم sounds like \"galam\".",
                "وايد means \"very / a lot\" and زين means \"good\" and also answers as \"OK\".",
                "Emiratis mix English naturally, but start in Arabic and you get a warmer reply.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.EMIRATI_BEDOUIN,
            country = "United Arab Emirates — Al Ain and the Western Region",
            greeting = GuidePhrase("حياك الله", "hayyak Allah", "God welcome you"),
            reply = GuidePhrase("الله يحياك", "Allah yhayyeek", "May God keep you welcome"),
            phrases = listOf(
                GuidePhrase("شو الأخبار؟", "shu al-akhbar?", "What's the news?"),
                GuidePhrase("هاي", "hay", "This (feminine)"),
                GuidePhrase("ريال", "rayal", "Man"),
                GuidePhrase("عيوز", "ayouz", "Elderly woman"),
                GuidePhrase("طاري", "tari", "A mention"),
            ),
            tips = listOf(
                "Al Ain and the west keep heavier Bedouin sounds: ق → گ and ك → چ.",
                "ريال addresses a man you do not know, عيوز an elderly woman — both are polite, not rude.",
                "Ask about the family before business; a slower opening is part of the etiquette.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.KUWAITI,
            country = "Kuwait",
            greeting = GuidePhrase("شلونك؟", "shloonak?", "How are you? (to a man)"),
            reply = GuidePhrase("بخير، الحمد لله", "bkhair, alhamdulillah", "Fine, thank God"),
            phrases = listOf(
                GuidePhrase("شنو تسوي؟", "shnu tsawwi?", "What are you doing?"),
                GuidePhrase("دق علي", "dig 3alay", "Call me"),
                GuidePhrase("دز لي", "diz li", "Send me"),
                GuidePhrase("صج؟", "sij?", "Really?"),
                GuidePhrase("قوة", "quwa", "Hi / bye on the phone"),
                GuidePhrase("عاد", "3ad", "Come on — emphasis"),
            ),
            tips = listOf(
                "قوة is both hello and goodbye on the phone in Kuwait — one word for the whole call.",
                "ك turns into چ: چاي for tea, چلب for dog. Skipping that is the first thing people notice.",
                "عاد adds insistence: زين عاد is \"oh come on, be reasonable\".",
                "Kuwaiti is fast and full of loanwords; short sentences land better than long ones.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.QATARI,
            country = "Qatar",
            greeting = GuidePhrase("شخبارك؟", "shkhbarak?", "How are you? (to a man)"),
            reply = GuidePhrase("بخير، الحمد لله", "bkhair, alhamdulillah", "Fine, thank God"),
            phrases = listOf(
                GuidePhrase("شلونك؟", "shloonak?", "How are you?"),
                GuidePhrase("وين تروح؟", "wain trooh?", "Where are you going?"),
                GuidePhrase("أكو", "aku", "There is"),
                GuidePhrase("ماكو", "maku", "There is not"),
                GuidePhrase("زين", "zain", "Good / OK"),
            ),
            tips = listOf(
                "Doha speech follows the Kuwaiti coast, but inland families keep Bedouin words and agreement.",
                "Use عاد for emphasis and زين for \"good\" or \"OK\" — both work in any Gulf country.",
                "Qataris soften ق towards g in fast speech; in careful speech it comes back towards q.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.BAHRAINI,
            country = "Bahrain — Manama and Muharraq",
            greeting = GuidePhrase("شلونك؟", "shloonak?", "How are you?"),
            reply = GuidePhrase("بخير، الحمد لله", "bkhair, alhamdulillah", "Fine, thank God"),
            phrases = listOf(
                GuidePhrase("چذي", "chithi", "Like this"),
                GuidePhrase("صج؟", "sij?", "Really?"),
                GuidePhrase("توه", "tawh", "Just now"),
                GuidePhrase("وين رايح؟", "wain rayih?", "Where are you going?"),
                GuidePhrase("أكو", "aku", "There is"),
            ),
            tips = listOf(
                "چذي (chithi) means \"like this\" — it is the word that marks a Bahraini speaker.",
                "Manama speech sits close to Kuwaiti and Eastern Saudi, so it travels well across the Gulf.",
                "توه means \"just now\": توه ياي, he has just arrived.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.BAHRANI,
            country = "Bahrain — the villages",
            greeting = GuidePhrase("شلونك؟", "shloonak?", "How are you?"),
            reply = GuidePhrase("بخير، الحمد لله", "bkhair, alhamdulillah", "Fine, thank God"),
            phrases = listOf(
                GuidePhrase("هاي", "hay", "This (feminine)"),
                GuidePhrase("عقب", "3agub", "After"),
                GuidePhrase("صج", "sij", "Really"),
                GuidePhrase("توه", "tawh", "Just now"),
                GuidePhrase("ماكو", "maku", "There is not"),
            ),
            tips = listOf(
                "Bahrani is the older Gulf layer: some Classical consonants survive that urban speech dropped.",
                "Villages around Manama each have a melody of their own; do not carry one village's word everywhere.",
                "أكو، ماكو and توه are safe across the whole of Bahrain.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.OMANI,
            country = "Oman — Muscat and the Batinah coast",
            greeting = GuidePhrase("السلام عليكم", "as-salamu alaykum", "Peace be upon you"),
            reply = GuidePhrase("وعليكم السلام", "wa alaykum as-salam", "And peace be upon you too"),
            phrases = listOf(
                GuidePhrase("شخبارك؟", "shkhbarak?", "How are you?"),
                GuidePhrase("موه تريد؟", "muh treed?", "What do you want?"),
                GuidePhrase("أريد", "areed", "I want"),
                GuidePhrase("تو", "taw", "Now"),
                GuidePhrase("غاوي", "ghawi", "Nice"),
                GuidePhrase("حبوب", "habub", "Friendly guy"),
            ),
            tips = listOf(
                "Omanis say أريد for \"I want\", not أبي — the quickest way to sound local.",
                "تو means \"now\" with one verb and \"no longer\" with another, so listen to the whole sentence.",
                "Muscat speech is slower and softer than Kuwaiti, and the qaf is often a real q.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.DHOFARI,
            country = "Oman — Dhofar and Salalah",
            greeting = GuidePhrase("كيف حالك؟", "kayf halak?", "How are you?"),
            reply = GuidePhrase("الحمد لله", "alhamdulillah", "Thank God (I'm well)"),
            phrases = listOf(
                GuidePhrase("هيش تريد؟", "haysh treed?", "What do you want?"),
                GuidePhrase("بغيت", "bghayt", "I want"),
                GuidePhrase("ذا", "dha", "This"),
                GuidePhrase("وايد", "wayed", "Very"),
            ),
            tips = listOf(
                "Dhofar uses هيش for \"what\" where Muscat uses موه — the Yemeni border is an hour away.",
                "Salalah has a Shehri/Jibbali layer under the Arabic, so a few everyday nouns have no Arabic root.",
                "Stick to the town forms from Salalah; the mountain dialects are much harder for outsiders.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.MSA,
            country = "Formal Arabic",
            greeting = GuidePhrase("السلام عليكم ورحمة الله", "as-salamu alaykum wa rahmatullah", "Peace be upon you and God's mercy"),
            reply = GuidePhrase("وعليكم السلام ورحمة الله", "wa alaykum as-salam wa rahmatullah", "And upon you too"),
            phrases = listOf(
                GuidePhrase("كيف حالك؟", "kayfa haluk?", "How are you?"),
                GuidePhrase("من فضلك", "min fadlik", "Please"),
                GuidePhrase("شكرًا جزيلًا", "shukran jazilan", "Thank you very much"),
                GuidePhrase("كم السعر؟", "kam as-si'r?", "How much is it?"),
                GuidePhrase("أين الحمام؟", "ayna al-hammam?", "Where is the toilet?"),
            ),
            tips = listOf(
                "Modern Standard Arabic is written and formal; nobody chats in it, but every Gulf speaker understands it.",
                "Use it for documents, news and official letters, not for ordering coffee.",
                "Case endings are usually dropped in speech; keep them for formal writing.",
            ),
        ),
        DialectGuide(
            dialect = Dialect.ENGLISH,
            country = "English",
            greeting = GuidePhrase("Hi, how's it going?", "Hi, how's it going?", "A friendly, neutral hello"),
            reply = GuidePhrase("Good, thanks — and you?", "Good, thanks — and you?", "The reply that keeps it going"),
            phrases = listOf(
                GuidePhrase("Could you say that again, please?", "-", "Asking for a repeat"),
                GuidePhrase("What does that mean?", "-", "Asking for a meaning"),
                GuidePhrase("How do you pronounce this?", "-", "Asking for pronunciation"),
            ),
            tips = listOf(
                "English mode answers in neutral international English — handy when you want an explanation rather than a dialect line.",
                "Ask for arabizi when you want the Latin spelling of an Arabic word.",
                "Switch the dialect chip back to a Gulf dialect when you want the answer in Arabic.",
            ),
        ),
    ).associateBy { it.dialect }
}
