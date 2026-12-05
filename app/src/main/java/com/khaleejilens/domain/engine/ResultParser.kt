package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.FalseFriend
import com.khaleejilens.domain.model.GrammarNote
import com.khaleejilens.domain.model.RegionalVariant
import com.khaleejilens.domain.model.TranslationRequest
import com.khaleejilens.domain.model.TranslationResult
import com.khaleejilens.domain.model.TranslationVariant
import com.khaleejilens.domain.model.WordBreakdown
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Tolerant parser: models occasionally wrap JSON in fences, add prose, or return a bare string.
 * Nothing here trusts the model's formatting.
 */
object ResultParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun extractJsonObject(raw: String): JsonObject? {
        val cleaned = raw.trim()
            .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
            .removeSuffix("```")
            .trim()
        parseObject(cleaned)?.let { return it }
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            parseObject(cleaned.substring(start, end + 1))?.let { return it }
        }
        return null
    }

    private fun parseObject(text: String): JsonObject? = try {
        json.parseToJsonElement(text).jsonObject
    } catch (_: Exception) {
        null
    }

    fun parse(raw: String, request: TranslationRequest, model: String, elapsedMs: Long): TranslationResult? {
        val obj = extractJsonObject(raw) ?: return fallback(raw, request, model, elapsedMs)
        val primary = obj.string("primary").orEmpty().ifBlank {
            obj.string("translation").orEmpty()
        }
        if (primary.isBlank()) return fallback(raw, request, model, elapsedMs)

        val words = obj.array("words").mapNotNull { element ->
            val o = element.asObjectOrNull() ?: return@mapNotNull null
            val word = o.string("word").orEmpty()
            if (word.isBlank()) return@mapNotNull null
            WordBreakdown(
                word = word,
                arabizi = o.string("arabizi").orEmpty(),
                meaning = o.string("meaning").orEmpty(),
                pos = o.string("pos").orEmpty(),
                preposition = o.string("preposition")?.takeIf { it.isNotBlank() && it != "null" },
                note = o.string("note")?.takeIf { it.isNotBlank() && it != "null" },
            )
        }
        val regional = obj.array("regionalAlternatives").mapNotNull { element ->
            val o = element.asObjectOrNull() ?: return@mapNotNull null
            val text = o.string("text").orEmpty()
            if (text.isBlank()) return@mapNotNull null
            RegionalVariant(dialect = o.string("dialect").orEmpty(), text = text)
        }
        val falseFriends = obj.array("falseFriends").mapNotNull { element ->
            val o = element.asObjectOrNull() ?: return@mapNotNull null
            val word = o.string("word").orEmpty()
            if (word.isBlank()) return@mapNotNull null
            FalseFriend(
                word = word,
                apparent = o.string("apparent").orEmpty(),
                actual = o.string("actual").orEmpty(),
                dialect = o.string("dialect").orEmpty(),
            )
        }
        val notes = obj.array("grammarNotes").mapNotNull { element ->
            val o = element.asObjectOrNull() ?: return@mapNotNull null
            val title = o.string("title").orEmpty()
            if (title.isBlank()) return@mapNotNull null
            GrammarNote(title = title, detail = o.string("detail").orEmpty())
        }
        val warnings = obj.array("warnings").mapNotNull { it.stringOrNull()?.takeIf(String::isNotBlank) }
        val medical = obj.array("medicalTerms").mapNotNull { it.stringOrNull()?.takeIf(String::isNotBlank) }

        return TranslationResult(
            sourceText = request.text.trim(),
            targetDialect = request.target.id,
            detectedScript = obj.string("detectedScript") ?: ScriptDetector.detect(request.text).kind.id,
            detectedSourceDialect = obj.string("detectedSourceDialect")?.takeIf { it != "unknown" },
            primary = primary.trim(),
            harakat = obj.string("harakat")?.takeIf { it.isNotBlank() },
            arabizi = obj.string("arabizi")?.takeIf { it.isNotBlank() },
            msa = obj.string("msa")?.takeIf { it.isNotBlank() },
            literal = obj.string("literal")?.takeIf { it.isNotBlank() },
            confidence = normalizeConfidence(obj.string("confidence")),
            registerFit = obj.string("registerFit")?.takeIf { it.isNotBlank() },
            words = words,
            regionalAlternatives = regional,
            alternatives = parseAlternatives(obj, primary),
            replies = parseReplies(obj),
            falseFriends = falseFriends,
            grammarNotes = notes,
            medicalTerms = medical,
            warnings = warnings,
            model = model,
            elapsedMs = elapsedMs,
        )
    }

    /**
     * "More translations": the same idea in other registers. Models label those rows in whatever
     * words they like, so a label is folded onto the fixed tier ladder; an unrecognised or missing
     * label stays blank and the UI shows no chip rather than pretending the row is "standard".
     */
    fun parseAlternatives(obj: JsonObject, primary: String): List<TranslationVariant> {
        val key = ALT_KEYS.firstOrNull { obj.array(it).isNotEmpty() } ?: return emptyList()
        val seen = HashSet<String>()
        seen += dedupeKey(primary)
        val out = ArrayList<TranslationVariant>()
        obj.array(key).forEach { element ->
            val o = element.asObjectOrNull()
            val text = (
                o?.string("text") ?: o?.string("translation") ?: o?.string("dialect") ?: o?.string("say")
                    ?: element.stringOrNull()
                ).orEmpty().trim()
            if (text.isBlank() || !seen.add(dedupeKey(text))) return@forEach
            out += TranslationVariant(
                text = text,
                arabizi = (o?.string("arabizi") ?: o?.string("roman") ?: o?.string("transliteration") ?: "").trim(),
                tier = normalizeTier(o?.string("tier") ?: o?.string("kind") ?: o?.string("label") ?: o?.string("style")),
                note = (o?.string("note") ?: o?.string("when") ?: o?.string("usage") ?: o?.string("hint") ?: "").trim(),
            )
        }
        return out.take(MAX_ALTERNATIVES)
    }

    fun parseAlternatives(raw: String, primary: String): List<TranslationVariant> =
        extractJsonObject(raw)?.let { parseAlternatives(it, primary) } ?: emptyList()

    /**
     * "How to reply": a greeting, blessing or condolence is a fixed formula, so what a learner needs
     * is what the listener says back. Rows carry no tier, so the UI shows no register chip on them.
     * Unlike alternatives, a reply may legitimately repeat a line (a greeting answered by the same
     * formula said back), so only repeats inside the reply list are dropped.
     */
    fun parseReplies(obj: JsonObject): List<TranslationVariant> {
        val key = REPLY_KEYS.firstOrNull { obj.array(it).isNotEmpty() } ?: return emptyList()
        val seen = HashSet<String>()
        val out = ArrayList<TranslationVariant>()
        obj.array(key).forEach { element ->
            val o = element.asObjectOrNull()
            val text = (
                o?.string("text") ?: o?.string("reply") ?: o?.string("response") ?: o?.string("translation")
                    ?: element.stringOrNull()
                ).orEmpty().trim()
            if (text.isBlank() || !seen.add(dedupeKey(text))) return@forEach
            out += TranslationVariant(
                text = text,
                arabizi = (o?.string("arabizi") ?: o?.string("roman") ?: o?.string("transliteration") ?: "").trim(),
                tier = "",
                note = (o?.string("note") ?: o?.string("meaning") ?: o?.string("when") ?: o?.string("usage") ?: "").trim(),
            )
        }
        return out.take(MAX_REPLIES)
    }

    fun parseReplies(raw: String): List<TranslationVariant> =
        extractJsonObject(raw)?.let { parseReplies(it) } ?: emptyList()

    fun normalizeTier(raw: String?): String {
        val value = raw?.trim()?.lowercase().orEmpty()
        if (value.isEmpty()) return ""
        TranslationVariant.TIERS.firstOrNull { it == value }?.let { return it }
        TIER_WORDS.forEach { (tier, words) -> if (words.any { value.contains(it) }) return tier }
        return ""
    }

    private fun dedupeKey(text: String): String = text
        .replace(Regex("[\\u064B-\\u0652\\u0670\\u0640]"), "")
        .replace(Regex("[\\u060C\\u061B\\u061F.,!?;:\"'()\\[\\]]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .lowercase()

    private const val MAX_ALTERNATIVES = 8
    private const val MAX_REPLIES = 5

    private val ALT_KEYS = listOf("alternatives", "moreTranslations", "variants", "options")
    private val REPLY_KEYS = listOf("replies", "responses", "howToReply", "replyOptions", "answers")

    private val TIER_WORDS: List<Pair<String, List<String>>> = listOf(
        TranslationVariant.SLANG to listOf("slang", "informal", "casual", "street", "youth", "playful", "سوق"),
        TranslationVariant.CLASSIC to listOf("classic", "literary", "poetic", "proverb", "quran", "msa", "fusha", "فصح", "أدب", "شعر"),
        TranslationVariant.POLITE to listOf("polite", "respect", "elder", "courtesy", "soften", "مهذب", "احترام"),
        TranslationVariant.PRO to listOf("pro", "professional", "advanced", "idiomatic", "fluent", "native", "polished", "copywriter", "احتراف", "متقدم"),
        TranslationVariant.FORMAL to listOf("formal", "business", "written", "official", "رسمي"),
        TranslationVariant.LOCAL to listOf("local", "regional", "dialect", "gulf", "khaleeji", "saudi", "emirati", "kuwaiti", "qatari", "bahraini", "omani", "greeting", "salutation", "لهج", "محلي", "تحية", "ترحيب"),
        TranslationVariant.STANDARD to listOf("standard", "plain", "everyday", "simple", "default", "direct", "عادي", "بسيط"),
    )

    fun parseScreenLines(raw: String): Map<Int, String> {        val obj = extractJsonObject(raw) ?: return emptyMap()
        val array = obj.array("lines")
        if (array.isEmpty()) {
            // Some models return {"1":"...","2":"..."} instead of objects.
            val map = LinkedHashMap<Int, String>()
            obj.forEach { (key, value) ->
                val index = key.toIntOrNull()
                val text = value.stringOrNull()
                if (index != null && !text.isNullOrBlank()) map[index] = text
            }
            return map
        }
        val out = LinkedHashMap<Int, String>()
        array.forEach { element ->
            val o = element.asObjectOrNull() ?: return@forEach
            val index = o.string("i")?.toIntOrNull() ?: o.string("index")?.toIntOrNull()
            val text = o.string("t") ?: o.string("text") ?: o.string("translation")
            if (index != null && !text.isNullOrBlank()) out[index] = text
        }
        return out
    }

    /**
     * The second (review) pass answers a smaller schema than a translation: a corrected line,
     * its optional harakat/arabizi, a confidence and the issues that were fixed.
     */
    fun parseReview(raw: String): ReviewFix? {
        val obj = extractJsonObject(raw) ?: return null
        val primary = obj.string("primary").orEmpty().ifBlank { obj.string("translation").orEmpty() }.trim()
        if (primary.isBlank()) return null
        val issues = obj.array("issues").mapNotNull { element ->
            element.stringOrNull()?.trim()?.takeIf { it.isNotBlank() }
        }
        return ReviewFix(
            primary = primary,
            harakat = obj.string("harakat")?.trim()?.takeIf { it.isNotBlank() },
            arabizi = obj.string("arabizi")?.trim()?.takeIf { it.isNotBlank() },
            confidence = obj.string("confidence")?.trim()?.lowercase()?.takeIf { it in setOf("high", "medium", "low") },
            issues = issues.take(5),
        )
    }

    /** Last-resort when the model returned plain text instead of JSON. */
    private fun fallback(raw: String, request: TranslationRequest, model: String, elapsedMs: Long): TranslationResult? {
        val text = raw.trim()
            .removePrefix("```").removeSuffix("```")
            .replace(Regex("^\\s*\"|\"\\s*$"), "")
            .trim()
        if (text.length < 1) return null
        if (text.startsWith("{")) return null
        val line = text.lines().firstOrNull { it.isNotBlank() }?.trim() ?: return null
        return TranslationResult(
            sourceText = request.text.trim(),
            targetDialect = request.target.id,
            detectedScript = ScriptDetector.detect(request.text).kind.id,
            primary = line,
            confidence = "low",
            model = model,
            elapsedMs = elapsedMs,
            warnings = listOf("The model answered in plain text; structure was recovered from the first line."),
        )
    }

    private fun normalizeConfidence(value: String?): String =
        when (value?.trim()?.lowercase()) {
            "high", "very high" -> "high"
            "low", "very low" -> "low"
            else -> "medium"
        }

    private fun JsonObject.string(key: String): String? = this[key]?.stringOrNull()

    private fun JsonObject.array(key: String): List<JsonElement> {
        val element = this[key] ?: return emptyList()
        return try {
            element.jsonArray.toList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun JsonElement.asObjectOrNull(): JsonObject? = try {
        jsonObject
    } catch (_: Exception) {
        null
    }

    private fun JsonElement.stringOrNull(): String? = try {
        if (this is JsonPrimitive) {
            if (isString) contentOrNull else contentOrNull
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }
}

/** What the [TranslationAccuracy.ACCURATE] review pass returned. */
data class ReviewFix(
    val primary: String,
    val harakat: String?,
    val arabizi: String?,
    val confidence: String?,
    val issues: List<String>,
)
