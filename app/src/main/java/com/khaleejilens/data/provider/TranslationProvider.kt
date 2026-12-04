package com.khaleejilens.data.provider

import kotlinx.serialization.Serializable

/** How a provider is spoken to. Most vendors expose the OpenAI chat-completions schema. */
enum class Wire { ANTHROPIC, GEMINI, OPENAI }

/** One message in a conversation; `fromUser` picks the user/assistant role for each vendor. */
data class ChatTurn(val fromUser: Boolean, val text: String)

/** What it costs to start with a company, shown as a badge beside its name in Settings. */
enum class ProviderAccess(val label: String) {
    FREE("Free"),
    FREE_TIER("Free tier"),
    PAID("Paid"),
    LOCAL("Local"),
    BYO("Your key"),
}

@Serializable
enum class ProviderKind(
    val id: String,
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val keyHint: String,
    val suggestedModels: List<String> = emptyList(),
    val keyOptional: Boolean = false,
    val wire: Wire = Wire.OPENAI,
    /** Azure needs the user's own resource host, so the default URL is only a template. */
    val requiresBaseUrl: Boolean = false,
) {
    ANTHROPIC(
        id = "anthropic",
        label = "Claude (Anthropic)",
        defaultBaseUrl = "https://api.anthropic.com",
        defaultModel = "claude-sonnet-4-5",
        keyHint = "sk-ant-…",
        suggestedModels = listOf("claude-opus-4-5", "claude-sonnet-4-5", "claude-haiku-4-5", "claude-3-7-sonnet-latest"),
        wire = Wire.ANTHROPIC,
    ),
    GEMINI(
        id = "gemini",
        label = "Gemini (Google AI Studio)",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        // Alias, not a pinned version: Google retires pinned ids for new keys (gemini-2.5-flash already is).
        defaultModel = "gemini-flash-latest",
        keyHint = "AIza…",
        suggestedModels = listOf(
            "gemini-flash-latest", "gemini-flash-lite-latest", "gemini-3.5-flash-lite",
            "gemini-2.5-pro", "gemma-4-31b-it", "gemma-4-26b-a4b-it",
        ),
        wire = Wire.GEMINI,
    ),
    OPENAI(
        id = "openai",
        label = "OpenAI (GPT)",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        keyHint = "sk-…",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini", "gpt-4.1", "o4-mini"),
    ),
    OPENROUTER(
        id = "openrouter",
        label = "OpenRouter (300+ models)",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        keyHint = "sk-or-v1-…",
        suggestedModels = listOf(
            "google/gemini-2.5-flash", "anthropic/claude-sonnet-4.5", "openai/gpt-4o-mini",
            "deepseek/deepseek-chat", "qwen/qwen-2.5-72b-instruct", "meta-llama/llama-3.3-70b-instruct",
        ),
    ),
    GROQ(
        id = "groq",
        label = "Groq (fast Llama/Qwen)",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        keyHint = "gsk_…",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile", "llama-3.1-8b-instant",
            "openai/gpt-oss-120b", "qwen/qwen3-32b",
        ),
    ),
    DEEPSEEK(
        id = "deepseek",
        label = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        keyHint = "sk-…",
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner"),
    ),
    MISTRAL(
        id = "mistral",
        label = "Mistral AI",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultModel = "mistral-large-latest",
        keyHint = "…",
        suggestedModels = listOf("mistral-large-latest", "mistral-small-latest", "open-mistral-nemo"),
    ),
    XAI(
        id = "xai",
        label = "xAI (Grok)",
        defaultBaseUrl = "https://api.x.ai/v1",
        defaultModel = "grok-4",
        keyHint = "xai-…",
        suggestedModels = listOf("grok-4", "grok-3", "grok-3-mini"),
    ),
    TOGETHER(
        id = "together",
        label = "Together AI",
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        keyHint = "…",
        suggestedModels = listOf(
            "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            "Qwen/Qwen2.5-72B-Instruct-Turbo",
            "mistralai/Mixtral-8x7B-Instruct-v0.1",
        ),
    ),
    CEREBRAS(
        id = "cerebras",
        label = "Cerebras (very fast)",
        defaultBaseUrl = "https://api.cerebras.ai/v1",
        defaultModel = "llama-3.3-70b",
        keyHint = "csk-…",
        suggestedModels = listOf("llama-3.3-70b", "llama3.1-8b", "qwen-3-32b", "gpt-oss-120b"),
    ),
    FIREWORKS(
        id = "fireworks",
        label = "Fireworks AI",
        defaultBaseUrl = "https://api.fireworks.ai/inference/v1",
        defaultModel = "accounts/fireworks/models/llama-v3p3-70b-instruct",
        keyHint = "fw_…",
        suggestedModels = listOf(
            "accounts/fireworks/models/llama-v3p3-70b-instruct",
            "accounts/fireworks/models/deepseek-v3",
            "accounts/fireworks/models/qwen3-235b-a22b",
        ),
    ),
    MOONSHOT(
        id = "moonshot",
        label = "Moonshot (Kimi)",
        defaultBaseUrl = "https://api.moonshot.ai/v1",
        defaultModel = "kimi-k2-0905-preview",
        keyHint = "sk-…",
        suggestedModels = listOf("kimi-k2-0905-preview", "moonshot-v1-32k", "moonshot-v1-8k"),
    ),
    ZHIPU(
        id = "zhipu",
        label = "Z.ai (GLM)",
        defaultBaseUrl = "https://api.z.ai/api/paas/v4",
        defaultModel = "glm-4.6",
        keyHint = "…",
        suggestedModels = listOf("glm-4.6", "glm-4.5", "glm-4.5-air"),
    ),
    DASHSCOPE(
        id = "dashscope",
        label = "Alibaba Qwen",
        defaultBaseUrl = "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen-plus",
        keyHint = "sk-…",
        suggestedModels = listOf("qwen-plus", "qwen-max", "qwen-turbo", "qwen3-235b-a22b"),
    ),
    PERPLEXITY(
        id = "perplexity",
        label = "Perplexity (Sonar)",
        defaultBaseUrl = "https://api.perplexity.ai",
        defaultModel = "sonar-pro",
        keyHint = "pplx-…",
        suggestedModels = listOf("sonar-pro", "sonar", "sonar-reasoning"),
    ),
    SAMBANOVA(
        id = "sambanova",
        label = "SambaNova",
        defaultBaseUrl = "https://api.sambanova.ai/v1",
        defaultModel = "Meta-Llama-3.3-70B-Instruct",
        keyHint = "…",
        suggestedModels = listOf(
            "Meta-Llama-3.3-70B-Instruct",
            "DeepSeek-R1",
            "Llama-4-Maverick-17B-128E-Instruct",
        ),
    ),
    NEBIUS(
        id = "nebius",
        label = "Nebius AI Studio",
        defaultBaseUrl = "https://api.studio.nebius.ai/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        keyHint = "…",
        suggestedModels = listOf(
            "meta-llama/Llama-3.3-70B-Instruct",
            "Qwen/Qwen3-235B-A22B",
            "deepseek-ai/DeepSeek-V3",
        ),
    ),
    HYPERBOLIC(
        id = "hyperbolic",
        label = "Hyperbolic",
        defaultBaseUrl = "https://api.hyperbolic.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct",
        keyHint = "eyJ…",
        suggestedModels = listOf("meta-llama/Llama-3.3-70B-Instruct", "Qwen/Qwen3-235B-A22B"),
    ),
    NVIDIA(
        id = "nvidia",
        label = "NVIDIA NIM",
        defaultBaseUrl = "https://integrate.api.nvidia.com/v1",
        defaultModel = "meta/llama-3.3-70b-instruct",
        keyHint = "nvapi-…",
        suggestedModels = listOf(
            "meta/llama-3.3-70b-instruct",
            "nvidia/llama-3.1-nemotron-70b-instruct",
            "deepseek-ai/deepseek-r1",
        ),
    ),
    GITHUB_MODELS(
        id = "github",
        label = "GitHub Models",
        defaultBaseUrl = "https://models.github.ai/inference",
        defaultModel = "openai/gpt-4.1-mini",
        keyHint = "ghp_… or a fine-grained token",
        suggestedModels = listOf("openai/gpt-4.1-mini", "openai/gpt-4o", "meta/Llama-3.3-70B-Instruct"),
    ),
    AZURE(
        id = "azure",
        label = "Azure OpenAI",
        // Template: Azure wants your own resource host, pasted in the endpoint field below.
        defaultBaseUrl = "https://YOUR-RESOURCE.openai.azure.com/openai/v1",
        defaultModel = "gpt-4o-mini",
        keyHint = "Azure API key",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"),
        requiresBaseUrl = true,
    ),
    VERCEL_GATEWAY(
        id = "vercel",
        label = "Vercel AI Gateway",
        defaultBaseUrl = "https://ai-gateway.vercel.sh/v1",
        defaultModel = "openai/gpt-4o-mini",
        keyHint = "…",
        suggestedModels = listOf(
            "openai/gpt-4o-mini", "anthropic/claude-sonnet-4.5", "google/gemini-2.5-flash",
        ),
    ),
    OLLAMA(
        id = "ollama",
        label = "Local (Ollama / LM Studio)",
        defaultBaseUrl = "http://10.0.2.2:11434/v1",
        defaultModel = "llama3.1",
        keyHint = "no key needed",
        suggestedModels = listOf("llama3.1", "qwen2.5", "gemma2"),
        keyOptional = true,
    ),
    CUSTOM(
        id = "custom",
        label = "Custom endpoint (OpenAI-compatible)",
        defaultBaseUrl = "https://your-endpoint.example/v1",
        defaultModel = "your-model",
        keyHint = "your key",
        requiresBaseUrl = true,
    );

    /** "Gemini (Google AI Studio)" -> "Gemini", for chips that must stay one line. */
    val shortName: String get() = label.substringBefore(" (")

    val starterModels: List<String> get() = (suggestedModels + defaultModel).distinct()

    /** Whether a key can be used without adding billing first. */
    val access: ProviderAccess
        get() = when (this) {
            GEMINI, OPENROUTER, GROQ, MISTRAL, CEREBRAS, ZHIPU, DASHSCOPE, SAMBANOVA,
            NEBIUS, NVIDIA, GITHUB_MODELS, VERCEL_GATEWAY -> ProviderAccess.FREE_TIER
            OLLAMA -> ProviderAccess.LOCAL
            CUSTOM -> ProviderAccess.BYO
            ANTHROPIC, OPENAI, DEEPSEEK, XAI, TOGETHER, FIREWORKS, MOONSHOT,
            PERPLEXITY, HYPERBOLIC, AZURE -> ProviderAccess.PAID
        }

    /** An example model id shown beside the company, so the chosen model has a name on screen. */
    val sampleTitle: String get() = suggestedModels.firstOrNull() ?: defaultModel

    val isOpenAiWire: Boolean get() = wire == Wire.OPENAI

    companion object {
        fun fromId(id: String?): ProviderKind = entries.firstOrNull { it.id == id } ?: ANTHROPIC
    }
}

@Serializable
data class ProviderConfig(
    val kind: ProviderKind = ProviderKind.ANTHROPIC,
    val apiKey: String = "",
    val baseUrl: String = "",
    val model: String = "",
    val temperature: Double = 0.3,
    val maxTokens: Int = 2048,
) {
    val effectiveBaseUrl: String get() = baseUrl.ifBlank { kind.defaultBaseUrl }.trimEnd('/')
    val effectiveModel: String get() = model.ifBlank { kind.defaultModel }

    /** Host of an Azure resource: it authenticates with an api-key header as well as a bearer token. */
    val isAzure: Boolean get() = kind == ProviderKind.AZURE || effectiveBaseUrl.contains(".openai.azure.com")

    /** OpenRouter speaks the OpenAI schema but publishes per-model prices and the key's own limit. */
    val isOpenRouter: Boolean
        get() = kind == ProviderKind.OPENROUTER || effectiveBaseUrl.contains("openrouter.ai")

    /** The user still has to paste their own resource URL before this provider can work. */
    val needsEndpoint: Boolean get() = kind.requiresBaseUrl && baseUrl.isBlank()

    /** Chat-completions base for OpenAI-wire providers; tolerates a pasted full call URL. */
    val chatBaseUrl: String
        get() = effectiveBaseUrl
            .removeSuffix("/chat/completions")
            .removeSuffix("/v1/chat/completions")
            .trimEnd('/')

    /**
     * Google's REST path is fixed: /v1beta/models/<model>:verb. A pasted base URL often carries
     * "/v1beta", "/models" or even the whole ":generateContent" call already, and a duplicate
     * segment turns every request into a 404 that looks like a bad model name.
     */
    val geminiBaseUrl: String
        get() {
            var raw = baseUrl.ifBlank { ProviderKind.GEMINI.defaultBaseUrl }.trim()
            if (raw.isBlank()) raw = ProviderKind.GEMINI.defaultBaseUrl
            if (!raw.startsWith("http://") && !raw.startsWith("https://")) raw = "https://$raw"
            var base = raw.trimEnd('/')
            base = base.substringBefore(":streamGenerateContent").substringBefore(":generateContent")
            base = base.replace(Regex("/models/[^/]+$"), "")
            var changed = true
            while (changed) {
                changed = false
                for (suffix in listOf("/v1beta", "/v1", "/models")) {
                    if (base.endsWith(suffix)) {
                        base = base.removeSuffix(suffix).trimEnd('/')
                        changed = true
                    }
                }
            }
            return base.ifBlank { "https://generativelanguage.googleapis.com" }
        }

    val geminiModel: String
        get() = effectiveModel
            .substringBefore(":generateContent")
            .substringBefore(":streamGenerateContent")
            .removePrefix("models/")
            .trim()

    val isConfigured: Boolean
        get() = (apiKey.isNotBlank() || kind.keyOptional) && effectiveModel.isNotBlank() && !needsEndpoint
}

class ProviderException(message: String, val statusCode: Int = 0, cause: Throwable? = null) : Exception(message, cause) {
    val isAuth: Boolean get() = statusCode == 401 || statusCode == 403
    val isQuota: Boolean get() = statusCode == 429
}

interface TranslationProvider {
    val kind: ProviderKind
    suspend fun complete(
        config: ProviderConfig,
        system: String,
        user: String,
        onDelta: (String) -> Unit = {},
    ): String
}
