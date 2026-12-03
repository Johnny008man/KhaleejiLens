package com.khaleejilens.domain.engine

import com.khaleejilens.domain.model.FalseFriend
import com.khaleejilens.domain.model.GrammarNote
import com.khaleejilens.domain.model.RegionalVariant
import com.khaleejilens.domain.model.TranslationRequest
import com.khaleejilens.domain.model.TranslationResult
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
        val alternatives = obj.array("regionalAlternatives").mapNotNull { element ->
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
            regionalAlternatives = alternatives,
            falseFriends = falseFriends,
            grammarNotes = notes,
            medicalTerms = medical,
            warnings = warnings,
            model = model,
            elapsedMs = elapsedMs,
        )
    }

    fun parseScreenLines(raw: String): Map<Int, String> {
        val obj = extractJsonObject(raw) ?: return emptyMap()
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
