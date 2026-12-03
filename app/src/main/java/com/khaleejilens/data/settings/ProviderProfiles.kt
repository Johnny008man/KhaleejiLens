package com.khaleejilens.data.settings

import com.khaleejilens.data.provider.ProviderKind

/**
 * Each company keeps its own key, model and endpoint, so switching provider in Settings never asks
 * for the same setup twice. DataStore preference names are global, so every field is prefixed with
 * the provider id.
 */
object ProviderProfiles {

    fun keyName(kind: ProviderKind): String = "api_key_${kind.id}"

    fun modelName(kind: ProviderKind): String = "model_${kind.id}"

    fun baseUrlName(kind: ProviderKind): String = "base_url_${kind.id}"

    /** Settings stored before every provider had its own slot belong to the provider selected then. */
    fun legacyOwner(selectedId: String?): ProviderKind = ProviderKind.fromId(selectedId)

    /** The per-provider value wins; a blank one falls back to a legacy global value. */
    fun inherit(perProvider: String?, legacy: String?): String =
        perProvider?.takeIf { it.isNotBlank() } ?: legacy.orEmpty()
}
