package com.khaleejilens.data.provider

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

data class ModelEntry(val id: String)

/** What the key itself allows: parsed from the provider's own key endpoint. */
data class KeyCapability(
    val isFreeTier: Boolean = false,
    val usage: Double? = null,
    val limit: Double? = null,
    val limitRemaining: Double? = null,
) {
    /** False when the key cannot pay for a paid model; null when the provider does not say. */
    val canSpend: Boolean?
        get() = when {
            limitRemaining != null -> limitRemaining > 0.0
            isFreeTier -> false
            else -> null
        }

    val summary: String
        get() = when {
            isFreeTier -> "Free-tier key: Free models work, Paid ones need credit on the provider's site."
            limitRemaining != null -> "Credit left on this key: ${usd(limitRemaining)}."
            else -> "Key has no spend limit set from the app's side."
        }

    private fun usd(value: Double): String = String.format(Locale.US, "$%.2f", value)
}

data class ModelCatalog(
    val entries: List<ModelEntry> = emptyList(),
    val key: KeyCapability? = null,
) {
    val ids: List<String> get() = entries.map { it.id }
}

/**
 * Reads the catalogs vendors already return and turns them into [ModelEntry] rows.
 *
 * Rows carry no price label on purpose: a vendor's list price is not what the saved key is
 * charged (free tiers, credit, trials and promotional models all differ), so the picker shows the
 * real ids plus the key's own limits from its key endpoint instead of guessing per model.
 */
internal object ModelCatalogParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun openRouter(modelsJson: String, keyJson: String?): ModelCatalog {
        val entries = runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { element ->
                    element.jsonObject["id"]?.jsonPrimitive?.contentOrNull?.let(::ModelEntry)
                }
        }.getOrDefault(emptyList())
        return ModelCatalog(entries.sortedBy { it.id }, keyJson?.let(::parseKey))
    }

    fun openAi(modelsJson: String): ModelCatalog = ModelCatalog(
        runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                .filterNot(::isNotAChatModel)
                .sorted()
                .map(::ModelEntry)
        }.getOrDefault(emptyList()),
    )

    fun anthropic(modelsJson: String): ModelCatalog = ModelCatalog(
        runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                .sorted()
                .map(::ModelEntry)
        }.getOrDefault(emptyList()),
    )

    fun gemini(modelsJson: String): ModelCatalog = ModelCatalog(
        runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["models"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject }
                .filter { model ->
                    model["supportedGenerationMethods"]?.jsonArray
                        ?.any { it.jsonPrimitive.contentOrNull == "generateContent" } == true
                }
                .mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") }
                .filterNot(::isNotAChatModel)
                .distinct()
                .sorted()
                .map(::ModelEntry)
        }.getOrDefault(emptyList()),
    )

    fun parseKey(keyJson: String): KeyCapability? = runCatching {
        val data = json.parseToJsonElement(keyJson).jsonObject["data"]?.jsonObject ?: return null
        KeyCapability(
            isFreeTier = data["is_free_tier"]?.jsonPrimitive?.booleanOrNull ?: false,
            usage = data["usage"]?.jsonPrimitive?.doubleOrNull,
            limit = data["limit"]?.jsonPrimitive?.doubleOrNull,
            limitRemaining = data["limit_remaining"]?.jsonPrimitive?.doubleOrNull,
        )
    }.getOrNull()

    /** Models a vendor lists but that cannot answer a chat prompt. */
    fun isNotAChatModel(id: String): Boolean {
        val lower = id.lowercase()
        return listOf("embed", "whisper", "tts", "dall", "imagen", "veo", "aqa", "rerank", "moderation")
            .any { it in lower }
    }

    /** Entries for the curated list a card shows before a key is saved. */
    fun curated(kind: ProviderKind): ModelCatalog =
        ModelCatalog(kind.starterModels.map(::ModelEntry))
}
