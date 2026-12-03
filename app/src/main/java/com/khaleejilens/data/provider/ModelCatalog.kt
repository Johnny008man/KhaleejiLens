package com.khaleejilens.data.provider

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/** What one model costs on the saved key, so the picker can be read at a glance. */
enum class ModelBadge(val label: String) {
    /** Zero price per token: works without any credit. */
    FREE("Free"),

    /** Callable on the key's free quota, then billed or rate limited. */
    FREE_TIER("Free tier"),

    /** Billed per token out of the account's credit. */
    PAID("Paid"),

    /** The catalog says nothing about price; no pill is drawn rather than guessing. */
    UNKNOWN(""),
}

data class ModelEntry(
    val id: String,
    val badge: ModelBadge = ModelBadge.UNKNOWN,
)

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
    fun badgeFor(id: String): ModelBadge = entries.badgeFor(id)
    val freeCount: Int get() = entries.count { it.badge == ModelBadge.FREE }
    val paidCount: Int get() = entries.count { it.badge == ModelBadge.PAID }
}

fun List<ModelEntry>.badgeFor(id: String): ModelBadge =
    firstOrNull { it.id == id }?.badge ?: ModelBadge.UNKNOWN

/**
 * Reads the catalogs vendors already return and turns them into [ModelEntry] rows.
 *
 * OpenRouter's `/models` carries a `pricing` object per model (USD per token), so every row can be
 * labelled Free or Paid for real. Its `/key` endpoint says whether the saved key is free tier or
 * holds credit, which is what makes a Paid row usable or not. Vendors that list ids only get no
 * price pill; their company badge already names the access model.
 */
internal object ModelCatalogParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun openRouter(modelsJson: String, keyJson: String?): ModelCatalog {
        val entries = runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { element ->
                    val obj = element.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    ModelEntry(id, badgeFor(id, obj["pricing"] as? JsonObject))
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
                .map { ModelEntry(it, ModelBadge.UNKNOWN) }
        }.getOrDefault(emptyList()),
    )

    fun anthropic(modelsJson: String): ModelCatalog = ModelCatalog(
        runCatching {
            json.parseToJsonElement(modelsJson).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                .sorted()
                .map { ModelEntry(it, ModelBadge.UNKNOWN) }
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
                .map { ModelEntry(it, ModelBadge.UNKNOWN) }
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

    /**
     * A model is Free when every price the catalog quotes is zero. OpenRouter uses `-1` for
     * variable-priced routers, which counts as paid; a missing or unreadable price stays unknown.
     */
    fun badgeFor(id: String, pricing: JsonObject?): ModelBadge {
        if (id.endsWith(":free")) return ModelBadge.FREE
        if (pricing == null) return ModelBadge.UNKNOWN
        val prices = listOf("prompt", "completion", "request")
            .mapNotNull { key -> pricing[key]?.jsonPrimitive?.doubleOrNull }
        return when {
            prices.isEmpty() -> ModelBadge.UNKNOWN
            prices.all { it == 0.0 } -> ModelBadge.FREE
            else -> ModelBadge.PAID
        }
    }

    /** Models a vendor lists but that cannot answer a chat prompt. */
    fun isNotAChatModel(id: String): Boolean {
        val lower = id.lowercase()
        return listOf("embed", "whisper", "tts", "dall", "imagen", "veo", "aqa", "rerank", "moderation")
            .any { it in lower }
    }

    /** Entries for the curated list a card shows before a key is saved. */
    fun curated(kind: ProviderKind): ModelCatalog = ModelCatalog(
        kind.starterModels.map { id ->
            val badge = when {
                id.endsWith(":free") -> ModelBadge.FREE
                kind.access == ProviderAccess.FREE_TIER -> ModelBadge.FREE_TIER
                else -> ModelBadge.UNKNOWN
            }
            ModelEntry(id, badge)
        },
    )
}
