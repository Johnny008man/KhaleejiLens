package com.khaleejilens.data.prompt

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class DialectMarkers(
    val pronouns: List<String> = emptyList(),
    val question_words: List<String> = emptyList(),
    val negation: List<String> = emptyList(),
    val future: List<String> = emptyList(),
    val lexicon: List<String> = emptyList(),
)

@Serializable
data class DialectExample(
    val msa: String,
    val dialect: String,
    val note: String? = null,
)

/**
 * One file from the prompt pack (assets/prompts/dialects/&#42;.json). The pack ships its system
 * prompt in Arabic on purpose: the model answers in the dialect instead of sliding back to MSA.
 */
@Serializable
data class DialectPack(
    val id: String,
    @SerialName("name_ar") val nameAr: String,
    @SerialName("name_en") val nameEn: String,
    val region: String = "",
    val register: String = "spoken",
    val script: String = "arabic",
    @SerialName("system_prompt") val systemPrompt: String,
    val markers: DialectMarkers = DialectMarkers(),
    val examples: List<DialectExample> = emptyList(),
    val avoid: List<String> = emptyList(),
) {
    /** Compact block for the prompt: markers, forbidden words and few-shot pairs. */
    fun block(exampleCount: Int = 3): String = buildString {
        appendLine(systemPrompt)
        if (markers.pronouns.isNotEmpty()) appendLine("- ضمائر: ${markers.pronouns.joinToString("، ")}")
        if (markers.question_words.isNotEmpty()) appendLine("- أدوات سؤال: ${markers.question_words.joinToString("، ")}")
        if (markers.negation.isNotEmpty()) appendLine("- نفي: ${markers.negation.joinToString("، ")}")
        if (markers.future.isNotEmpty()) appendLine("- مستقبل: ${markers.future.joinToString("، ")}")
        if (markers.lexicon.isNotEmpty()) appendLine("- مفردات: ${markers.lexicon.joinToString("، ")}")
        if (avoid.isNotEmpty()) appendLine("- ممنوع استخدام: ${avoid.joinToString("، ")}")
        if (examples.isNotEmpty()) {
            appendLine("- أمثلة:")
            this@DialectPack.examples.take(exampleCount).forEach { appendLine("  فصحى: ${it.msa} ← لهجة: ${it.dialect}") }
        }
    }
}

@Singleton
class DialectPacks @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    val all: Map<String, DialectPack> by lazy { load() }

    fun gulf(): DialectPack? = all["gulf"]

    fun get(id: String): DialectPack? = all[id]

    private fun load(): Map<String, DialectPack> = try {
        val dir = "prompts/dialects"
        context.assets.list(dir).orEmpty()
            .filter { it.endsWith(".json") }
            .mapNotNull { name ->
                runCatching {
                    val text = context.assets.open("$dir/$name").bufferedReader().use { it.readText() }
                    json.decodeFromString<DialectPack>(text)
                }.getOrNull()
            }
            .associateBy { it.id }
    } catch (_: Exception) {
        emptyMap()
    }
}
