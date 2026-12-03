package com.khaleejilens.data.glossary

import com.khaleejilens.domain.engine.ScriptDetector
import com.khaleejilens.domain.model.GlossaryHit

/**
 * Curated Gulf vocabulary used as ground truth in the engine prompt and for offline
 * instant lookups. Dialect tags drive which form wins for the requested target.
 */
object Glossary {

    private data class Row(
        val english: String,
        val arabic: String,
        val arabizi: String,
        val dialects: String,
        val category: String,
        val note: String = "",
        val falseFriend: Boolean = false,
    )

    private val K = "kuwaiti,emirati,qatari,bahraini,sharqiya"
    private val U = "emirati,kuwaiti,qatari,bahraini"
    private val OM = "omani,bahrani,sharqiya"
    private val SA = "najdi,hejazi"

    private val rows: List<Row> = listOf(
        // Core particles and question words
        Row("what", "شنو", "shnu", K, "question"),
        Row("what (Najdi/Hijazi)", "وش / إيش", "wesh / aysh", SA, "question"),
        Row("what (Emirati)", "شو", "shu", "emirati,emirati_bedouin,omani,dhofari", "question"),
        Row("how", "شلون", "shloon", K, "question"),
        Row("how (Emirati)", "كيف", "kef", "emirati,emirati_bedouin,omani", "question"),
        Row("why", "ليش", "laysh", "kuwaiti,emirati,qatari,najdi,hejazi,omani", "question"),
        Row("where", "وين", "wen", "kuwaiti,emirati,qatari,najdi,hejazi,omani,bahraini", "question"),
        Row("when", "متى", "mata", "all", "question"),
        Row("how much", "بكم", "bkam", "kuwaiti,emirati,qatari,bahraini,sharqiya", "question"),
        Row("who", "منو", "minu", "kuwaiti,emirati,qatari,bahraini", "question"),
        Row("which", "أي", "ay", "all", "question"),
        // Time
        Row("now", "الحين", "alheen", "kuwaiti,emirati,qatari,najdi,sharqiya,bahraini", "time"),
        Row("now (Hijazi)", "دحين", "dahheen", "hejazi", "time"),
        Row("now (Omani)", "تو", "taw", "omani,dhofari", "time"),
        Row("later", "بعدين", "ba3dain", "all", "time"),
        Row("early", "بدري", "badri", "all", "time"),
        Row("today", "اليوم", "alyoum", "all", "time"),
        Row("tomorrow", "باجر", "bajir", "kuwaiti,emirati,qatari,bahraini,omani", "time"),
        Row("yesterday", "أمس", "ams", "all", "time"),
        Row("always", "دايماً", "dayman", "all", "time"),
        Row("never", "أبداً", "abadan", "all", "time"),
        // Requests and politeness
        Row("I want", "أبي", "abi", "kuwaiti,qatari,bahraini,sharqiya,omani", "speech-act"),
        Row("I want (Emirati)", "أبا / أبغي", "aba / abghi", "emirati,emirati_bedouin", "speech-act"),
        Row("I want (Hijazi)", "أبغى", "abgha", "hejazi,najdi", "speech-act"),
        Row("please", "لو سمحت", "law samaht", "all", "politeness"),
        Row("thank you", "مشكور / يعطيك العافية", "mashkoor / ya3teek al3afya", "all", "politeness"),
        Row("excuse me / sorry", "السموحة", "alsamha", "kuwaiti,emirati,qatari,bahraini", "politeness"),
        Row("welcome (response)", "حياك الله", "hayyak allah", "kuwaiti,emirati,qatari,saudi", "politeness"),
        Row("at your service", "على راسي", "3ala rasi", "all Gulf", "politeness"),
        Row("no problem", "مافي مشكلة", "mafi mushkila", "all Gulf", "politeness"),
        Row("let's go", "يلا", "yalla", "all", "speech-act"),
        Row("come here", "تعال", "ta3al", "all", "speech-act"),
        Row("give me", "عطني", "3atni", "kuwaiti,emirati,qatari,bahraini", "speech-act"),
        Row("look", "شوف", "shoof", "all", "speech-act"),
        Row("listen", "اسمع", "isma3", "all", "speech-act"),
        Row("take", "خذ", "khuth", "all", "speech-act"),
        Row("bring", "جيب", "jeeb", "kuwaiti,emirati,qatari,bahraini,sharqiya", "speech-act"),
        Row("enough", "بس / خلاص", "bas / khalas", "all", "speech-act"),
        // Everyday nouns
        Row("money", "فلوس", "floos", "all Gulf", "money"),
        Row("car", "سيارة", "sayyara", "all", "transport"),
        Row("car (Bedouin)", "موتر", "mawter", "emirati_bedouin,najdi,sharqiya", "transport"),
        Row("road", "طريق", "tareej", "all", "transport"),
        Row("traffic jam", "زحمة", "zahma", "all", "transport"),
        Row("tea", "چاي", "chai", "kuwaiti,emirati,qatari,bahraini,sharqiya", "food"),
        Row("coffee (Arabic)", "قهوة", "gahwa", "all Gulf", "food"),
        Row("water", "ماي", "may", "kuwaiti,emirati,qatari,bahraini,sharqiya", "food"),
        Row("bread", "خبز", "khubz", "all", "food"),
        Row("breakfast", "ريوق", "rayoog", "kuwaiti,emirati,qatari,bahraini", "food"),
        Row("hungry", "يوعان", "yoo3an", "kuwaiti,emirati,qatari,sharqiya", "food"),
        Row("thirsty", "عطشان", "3atshan", "all", "food"),
        Row("full (after eating)", "متروس", "matroos", "kuwaiti,emirati,qatari,bahraini", "food"),
        Row("delicious", "لذيذ / حلو", "latheeth / hilo", "all", "food"),
        Row("shop", "دكان / محل", "dukkan / mahal", "all Gulf", "shopping"),
        Row("expensive", "غالي", "ghali", "all", "shopping"),
        Row("cheap", "رخيص", "rakhees", "all", "shopping"),
        Row("discount", "خصم / تخفيض", "khasm", "all", "shopping"),
        Row("salad", "سلطة", "salata", "all", "food", falseFriend = false),
        // People and relationships
        Row("friend", "صاحبي", "sa7bi", "all Gulf", "people"),
        Row("man", "ريال", "rayal", "emirati,omani", "people", "Not ريال = Saudi currency in this sense.", true),
        Row("girl / young woman", "بنت", "bint", "all", "people"),
        Row("boy", "ولد", "walad", "all", "people"),
        Row("child", "ياهل", "yahil", "emirati,kuwaiti", "people", "Bahraini/Qatari: ياهل means child, not \"ignorant\".", true),
        Row("family", "عيبة / أهل", "3ayla / ahal", "all Gulf", "people"),
        Row("wife", "مرتي", "marti", "all Gulf", "people"),
        Row("husband", "ريلي", "rayli", "all Gulf", "people"),
        Row("neighbour", "الجيران", "aljiran", "all", "people"),
        Row("old woman", "عيوز", "3ayooz", "kuwaiti,emirati,qatari,bahraini", "people"),
        Row("old man", "شيبة / بو", "sheeba / bu", "all Gulf", "people"),
        Row("wedding", "عرس", "3irs", "all Gulf", "social"),
        Row("invitation / feast", "عزيمة", "3azeema", "all Gulf", "social"),
        Row("congratulations", "مبروك", "mabrook", "all", "social"),
        Row("God willing", "إن شاء الله", "inshallah", "all", "social"),
        Row("well done / bravo", "عافاك الله", "3afak allah", "all Gulf", "social"),
        // Feelings and states
        Row("happy", "مبسوط", "mabsoot", "all Gulf", "feelings"),
        Row("sad", "زعلان", "za3lan", "all Gulf", "feelings"),
        Row("tired", "تعبان", "ta3ban", "all Gulf", "feelings"),
        Row("afraid", "خايف", "khayef", "all Gulf", "feelings"),
        Row("angry", "معصب", "m3assib", "kuwaiti,emirati,qatari,najdi", "feelings"),
        Row("sick", "مريض / تعبان", "mareed / ta3ban", "all", "health"),
        Row("pain", "ألم / وجع", "alam / waja3", "all", "health"),
        Row("fever", "حرارة", "harara", "all", "health"),
        Row("headache", "صداع", "sida3", "all", "health"),
        Row("stomach ache", "معدة", "mi3da", "all", "health"),
        Row("pharmacy", "صيدلية", "saydaliya", "all", "health"),
        Row("doctor", "دكتور", "doktoor", "all", "health"),
        Row("hospital", "مستشفى", "mustashfa", "all", "health"),
        // Work and money
        Row("work", "شغل / دوام", "shugl / dawam", "all Gulf", "work"),
        Row("salary", "راتب / معاش", "rateb / ma3ash", "all", "work"),
        Row("meeting", "اجتماع", "ijtima3", "all", "work"),
        Row("boss", "المدير / الباشا", "almudeer / albasha", "all Gulf", "work"),
        Row("holiday", "إجازة", "ijaza", "all", "work"),
        Row("overtime", "أوفر تايم", "over time", "kuwaiti,emirati,qatari", "work", "English loan kept as-is."),
        Row("free", "فاضي / ببلاش", "fadhi / bbalash", "all Gulf", "money"),
        Row("a little", "شوي", "shway", "all Gulf", "quantity"),
        Row("a lot", "وايد", "wayed", "kuwaiti,emirati,qatari,bahraini,sharqiya", "quantity"),
        Row("a lot (Najdi)", "مرّة / حيل", "marra / heel", "najdi,hejazi", "quantity"),
        // Verbs people actually say
        Row("to go", "أروح", "arooh", "all", "verb"),
        Row("to come", "أيي", "aye", "kuwaiti,emirati,qatari,bahraini", "verb"),
        Row("to eat", "آكل", "akel", "all", "verb"),
        Row("to drink", "أشرب", "ashrab", "all", "verb"),
        Row("to see", "أشوف", "ashoof", "all", "verb"),
        Row("to know", "أعرف", "a3rif", "all", "verb"),
        Row("to understand", "أفهم", "afham", "all", "verb"),
        Row("to speak", "أتكلم / أحچي", "atkallam / ahchi", "kuwaiti,emirati,qatari,bahraini,sharqiya", "verb"),
        Row("to call (phone)", "أدق", "adig", "kuwaiti,emirati,qatari,bahraini", "verb"),
        Row("to send", "أدز", "adiz", "kuwaiti,emirati,qatari,bahraini", "verb"),
        Row("to buy", "أشتري", "ashtiri", "all", "verb"),
        Row("to sleep", "أنام", "anam", "all", "verb"),
        Row("to wait", "أستنى", "astanna", "all Gulf", "verb"),
        Row("to help", "أساعد", "asa3id", "all", "verb"),
        Row("to finish", "أخلص", "akhallis", "all", "verb"),
        Row("to open", "أفتح", "aftah", "all", "verb"),
        Row("to close", "أسكّر", "askirr", "all Gulf", "verb"),
        // Gaming and social media
        Row("game", "لعبة", "lu3ba", "all", "gaming"),
        Row("player", "لاعب", "la3ib", "all", "gaming"),
        Row("team", "فريق", "fareej", "all", "gaming"),
        Row("lobby", "لوبي", "lobby", "all Gulf", "gaming"),
        Row("server", "سيرفر", "server", "all Gulf", "gaming"),
        Row("rank", "رانك", "rank", "all Gulf", "gaming"),
        Row("match", "ماتش", "match", "all Gulf", "gaming"),
        Row("lag", "لاق", "lag", "all Gulf", "gaming"),
        Row("noob / beginner", "نوب", "noob", "all Gulf", "gaming"),
        Row("nice shot", "شوت حلو", "shoot hilo", "all Gulf", "gaming"),
        Row("well played", "لعبت زين", "la3abt zain", "all Gulf", "gaming"),
        Row("let's queue", "يلا ندخل", "yalla ndikhil", "all Gulf", "gaming"),
        // False friends a learner must know
        Row("hurry / quickly", "على طول", "3ala tool", "all Gulf", "false-friend", "In Gulf, على طول means immediately, not \"along the road\".", true),
        Row("to take (a photo)", "أصور", "asoower", "all", "false-friend", "\"صور\" is images; superlatives with صورة are unrelated.", true),
        Row("never mind / whatever", "معليش", "ma3lesh", "all Gulf", "false-friend", "Means \"never mind / no harm\"; Hijazi uses معلش too, not \"not good\".", true),
        Row("much / many", "كثير", "katheer", "all Gulf", "false-friend", "كثير in Gulf speech often replaces MSA جداً.", true),
    )

    val size: Int get() = rows.size

    fun all(category: String? = null): List<GlossaryHit> =
        rows.asSequence()
            .filter { category == null || it.category == category }
            .map { hit(it) }
            .toList()

    private fun hit(row: Row): GlossaryHit = GlossaryHit(
        english = row.english,
        arabic = row.arabic,
        arabizi = row.arabizi,
        dialects = row.dialects.split(",").map(String::trim),
        category = row.category,
        note = row.note,
        isFalseFriend = row.falseFriend,
    )

    /** Glossary rows whose English or Arabic form appears in the message. */
    fun forText(text: String, targetDialect: String, limit: Int = 40): List<GlossaryHit> {
        val normalized = ScriptDetector.normalizeArabic(text).lowercase()
        val words = ScriptDetector.tokenize(text).map { it.lowercase() }
        if (normalized.isBlank() && words.isEmpty()) return emptyList()
        val scored = rows.mapNotNull { row ->
            var score = 0
            val arabicNorm = ScriptDetector.normalizeArabic(row.arabic)
            if (arabicNorm.isNotBlank() && normalized.contains(arabicNorm)) score += 3
            val englishKey = row.english.substringBefore(" (").trim().lowercase()
            if (englishKey.split(" ", "/").any { part -> part.length > 2 && words.contains(part) }) score += 2
            if (row.dialects.contains(targetDialect) || row.dialects.contains("all")) score += 1
            if (score > 0) row to score else null
        }
        val sorted = scored.sortedWith(
            compareByDescending<Pair<Row, Int>> { it.second }
                .thenByDescending { it.first.dialects.contains(targetDialect) }
                .thenBy { it.first.dialects.contains("all") },
        )
        return sorted.take(limit).map { hit(it.first) }
    }

    /** Instant offline lookup, used by the wordbook editor and the overlay explain sheet. */
    fun lookup(word: String): GlossaryHit? {
        val target = word.trim().lowercase()
        if (target.isBlank()) return null
        val norm = ScriptDetector.normalizeArabic(target)
        return rows.firstOrNull { row ->
            row.arabic.split("/", "،").map { ScriptDetector.normalizeArabic(it.trim()) }.any { it == norm } ||
                row.arabizi.split("/").map { it.trim().lowercase() }.contains(target) ||
                row.english.split("/").map { it.trim().lowercase() }.contains(target)
        }?.let(::hit)
    }

    fun categories(): List<String> = rows.map { it.category }.distinct().sorted()
}
