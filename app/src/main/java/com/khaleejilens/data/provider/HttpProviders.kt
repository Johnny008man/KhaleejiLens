package com.khaleejilens.data.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Real provider implementations. Keys are supplied per call from encrypted storage and are
 * never compiled into the APK, logged, or attached to anything but the provider's own host.
 */
class HttpProviders(
    client: OkHttpClient = defaultClient(),
) {
    private val http = client
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** The (model, body) pair that last answered, per key and base URL: probing costs a round trip. */
    private val geminiRoutes = java.util.concurrent.ConcurrentHashMap<String, GeminiRoute>()

    private data class GeminiRoute(val model: String, val stage: Int)

    suspend fun complete(
        config: ProviderConfig,
        system: String,
        user: String,
        onDelta: (String) -> Unit,
    ): String = chat(config, system, listOf(ChatTurn(fromUser = true, text = user)), onDelta)

    /** A multi-turn conversation, so the assistant remembers what was already said. */
    suspend fun chat(
        config: ProviderConfig,
        system: String,
        turns: List<ChatTurn>,
        onDelta: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val folded = foldTurns(turns)
        if (folded.isEmpty()) throw ProviderException("There is nothing to send yet.")
        when (config.kind.wire) {
            Wire.ANTHROPIC -> anthropic(config, system, folded, onDelta)
            Wire.GEMINI -> gemini(config, system, folded, onDelta)
            Wire.OPENAI -> openAiCompatible(config, system, folded, onDelta)
        }
    }

    /** Vendors expect alternating roles; a second user turn after a failed reply folds into one. */
    private fun foldTurns(turns: List<ChatTurn>): List<ChatTurn> {
        val out = mutableListOf<ChatTurn>()
        turns.forEach { turn ->
            val last = out.lastOrNull()
            if (last != null && last.fromUser == turn.fromUser) {
                out[out.lastIndex] = last.copy(text = last.text + "\n\n" + turn.text)
            } else {
                out += turn
            }
        }
        return out
    }

    private fun anthropic(config: ProviderConfig, system: String, turns: List<ChatTurn>, onDelta: (String) -> Unit): String {
        val body = buildJsonObject {
            put("model", config.effectiveModel)
            put("max_tokens", config.maxTokens)
            put("temperature", config.temperature)
            put("stream", true)
            put("system", system)
            put("messages", buildJsonArray {
                turns.forEach { turn ->
                    add(buildJsonObject {
                        put("role", if (turn.fromUser) "user" else "assistant")
                        put("content", turn.text)
                    })
                }
            })
        }
        val request = Request.Builder()
            .url("${config.effectiveBaseUrl}/v1/messages")
            .header("x-api-key", config.apiKey)
            .header("anthropic-version", "2023-06-01")
            .header("accept", "text/event-stream")
            .post(body.toString().toRequestBody(JSON))
            .build()
        return stream(request) { obj ->
            if (obj["type"]?.jsonPrimitive?.contentOrNull == "content_block_delta") {
                obj["delta"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            } else null
        }.also { onDelta(it) }
    }

    private fun gemini(config: ProviderConfig, system: String, turns: List<ChatTurn>, onDelta: (String) -> Unit): String {
        // One unknown knob fails the whole request with a bare "invalid argument", and the
        // families disagree: Gemini 3 rejects `temperature` and `thinkingBudget`, Gemma rejects
        // `systemInstruction`. Each stage drops one, so one key works across model versions.
        val bodies = geminiBodies(config, system, turns)
        val cacheKey = "${config.geminiBaseUrl}|${config.geminiModel}|${config.apiKey.hashCode()}"
        val tried = LinkedHashSet<String>()
        var emitted = false
        val forward: (String) -> Unit = { emitted = true; onDelta(it) }

        fun run(model: String, stage: Int): String {
            val text = geminiStream(config, model, bodies[stage], forward)
            geminiRoutes[cacheKey] = GeminiRoute(model, stage)
            tried += model
            return text
        }

        fun retryable(e: ProviderException) = !emitted && (e.statusCode == 400 || e.statusCode == 404)

        var failure: ProviderException? = null
        fun tryStages(model: String, stages: IntRange): String? {
            for (stage in stages) {
                try {
                    return run(model, stage)
                } catch (e: ProviderException) {
                    if (!retryable(e)) throw e
                    failure = e
                }
            }
            return null
        }

        geminiRoutes[cacheKey]?.let { cached -> tryStages(cached.model, cached.stage..cached.stage)?.let { return it } }
        tryStages(config.geminiModel, bodies.indices)?.let { return it }

        // Google retires pinned ids and says so in the body: "update your code to use models/<id>".
        val replacement = Regex("""models/([A-Za-z0-9._\-]+)""")
            .findAll(failure?.message.orEmpty())
            .mapNotNull { it.groupValues.getOrNull(1)?.substringBefore(":")?.trim() }
            .firstOrNull { it.isNotBlank() && it != config.geminiModel }
        val spare = geminiModels(config).filter { it != config.geminiModel && it != replacement }
        if (replacement != null) tryStages(replacement, bodies.indices)?.let { return it }
        // Last resort: a chat model this key demonstrably lists, with the most compatible body.
        for (model in spare.take(2)) tryStages(model, bodies.lastIndex..bodies.lastIndex)?.let { return it }

        val failed = failure ?: ProviderException("Gemini rejected the request.", 400)
        val hint = if (spare.isEmpty()) {
            if (tried.isNotEmpty()) " Tried ${tried.joinToString(", ")}." else ""
        } else {
            " Tried ${tried.joinToString(", ")}. This key can use: ${spare.take(6).joinToString(", ")}."
        }
        throw ProviderException("${failed.message}$hint", failed.statusCode)
    }

    /** Request bodies from fullest to most compatible, so a rejected knob costs a retry, not the answer. */
    internal fun geminiBodies(config: ProviderConfig, system: String, user: String): List<JsonObject> =
        geminiBodies(config, system, listOf(ChatTurn(fromUser = true, text = user)))

    internal fun geminiBodies(config: ProviderConfig, system: String, turns: List<ChatTurn>): List<JsonObject> {
        fun body(temperature: Boolean, jsonMode: Boolean, thinking: String?, inlineSystem: Boolean): JsonObject =
            buildJsonObject {
                if (!inlineSystem) {
                    putJsonObject("systemInstruction") {
                        put("parts", buildJsonArray { add(buildJsonObject { put("text", system) }) })
                    }
                }
                put("contents", buildJsonArray {
                    turns.forEachIndexed { index, turn ->
                        add(buildJsonObject {
                            put("role", if (turn.fromUser) "user" else "model")
                            put("parts", buildJsonArray {
                                val prefix = if (inlineSystem && index == 0) "$system\n\n" else ""
                                add(buildJsonObject { put("text", prefix + turn.text) })
                            })
                        })
                    }
                })
                putJsonObject("generationConfig") {
                    if (temperature) put("temperature", config.temperature)
                    put("maxOutputTokens", config.maxTokens)
                    if (jsonMode) put("responseMimeType", "application/json")
                    // 2.5 Flash thinks by default and bills the reasoning against maxOutputTokens,
                    // which leaves short translations empty. Flash accepts budget 0; Gemini 3 wants
                    // a level instead and rejects the budget, which is what the later stages cover.
                    when (thinking) {
                        "budget" -> putJsonObject("thinkingConfig") { put("thinkingBudget", 0) }
                        "level" -> putJsonObject("thinkingConfig") { put("thinkingLevel", "low") }
                    }
                }
            }
        val flash = config.geminiModel.contains("flash") && !config.geminiModel.contains("pro")
        val budget = if (flash) "budget" else null
        return listOf(
            body(temperature = true, jsonMode = true, thinking = budget, inlineSystem = false),
            body(temperature = false, jsonMode = true, thinking = budget, inlineSystem = false),
            body(temperature = false, jsonMode = true, thinking = "level", inlineSystem = false),
            body(temperature = false, jsonMode = true, thinking = null, inlineSystem = false),
            body(temperature = false, jsonMode = false, thinking = null, inlineSystem = true),
        )
    }

    /** Answer text from a Gemini SSE chunk, skipping reasoning parts. */
    internal fun geminiAnswerText(obj: JsonObject): String? =
        obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject?.let { candidate ->
            candidate["content"]?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject }
                .filter { it["thought"]?.jsonPrimitive?.booleanOrNull != true }
                .mapNotNull { it["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("")
        }

    private fun geminiStream(config: ProviderConfig, model: String, body: JsonObject, onDelta: (String) -> Unit): String {
        val extract: (JsonObject) -> String? = ::geminiAnswerText
        var last: ProviderException? = null
        for (version in listOf("v1beta", "v1")) {
            val url = "${config.geminiBaseUrl}/$version/models/$model:streamGenerateContent?alt=sse"
            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", config.apiKey)
                .header("accept", "text/event-stream")
                .post(body.toString().toRequestBody(JSON))
                .build()
            try {
                return stream(request, extract).also(onDelta)
            } catch (e: ProviderException) {
                if (e.statusCode != 404) throw e
                last = e
            }
        }
        throw last ?: ProviderException("Gemini returned 404 for v1beta and v1.", 404)
    }

    /** Model ids for the model picker: live where the provider exposes a list, curated otherwise. */
    internal fun listModels(config: ProviderConfig): List<String> = when (config.kind.wire) {
        Wire.GEMINI -> geminiModels(config)
        Wire.ANTHROPIC -> anthropicModels(config)
        Wire.OPENAI -> openAiModels(config)
    }

    /**
     * The same list, with what each model costs on this key. OpenRouter publishes per-model prices
     * and the key's own limit, so those rows get a real Free/Paid pill; vendors that only list ids
     * keep the company-level access badge.
     */
    internal fun loadCatalog(config: ProviderConfig): ModelCatalog = when (config.kind.wire) {
        Wire.OPENAI -> when {
            // Azure has no account-wide model list; the deployments live in the portal.
            config.isAzure -> ModelCatalogParser.curated(config.kind)
            config.isOpenRouter -> ModelCatalogParser.openRouter(
                httpGet("${config.chatBaseUrl}/models", config.apiKey).orEmpty(),
                httpGet("${config.chatBaseUrl}/key", config.apiKey),
            )
            else -> ModelCatalogParser.openAi(httpGet("${config.chatBaseUrl}/models", config.apiKey).orEmpty())
        }
        Wire.ANTHROPIC -> ModelCatalogParser.anthropic(
            httpGet("${config.effectiveBaseUrl}/v1/models?limit=100", config.apiKey, anthropic = true).orEmpty(),
        )
        Wire.GEMINI -> ModelCatalogParser.gemini(
            httpGet("${config.geminiBaseUrl}/v1beta/models?pageSize=1000", config.apiKey, gemini = true).orEmpty(),
        )
    }

    private fun httpGet(url: String, apiKey: String, anthropic: Boolean = false, gemini: Boolean = false): String? = try {
        val request = Request.Builder()
            .url(url)
            .apply {
                when {
                    anthropic -> {
                        header("x-api-key", apiKey)
                        header("anthropic-version", "2023-06-01")
                    }
                    gemini -> header("x-goog-api-key", apiKey)
                    else -> header("authorization", "Bearer $apiKey")
                }
            }
            .get()
            .build()
        http.newCall(request).execute().use { res ->
            if (res.isSuccessful) res.body?.string() else null
        }
    } catch (_: Exception) {
        null
    }

    private fun anthropicModels(config: ProviderConfig): List<String> = try {
        val request = Request.Builder()
            .url("${config.effectiveBaseUrl}/v1/models?limit=100")
            .header("x-api-key", config.apiKey)
            .header("anthropic-version", "2023-06-01")
            .get()
            .build()
        http.newCall(request).execute().use { res ->
            if (!res.isSuccessful) return emptyList()
            val body = res.body?.string().orEmpty()
            json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
        }
    } catch (_: Exception) {
        emptyList()
    }

    private fun openAiModels(config: ProviderConfig): List<String> {
        // Azure has no account-wide model list; the deployment names live in the portal.
        if (config.isAzure) return emptyList()
        return try {
            val request = Request.Builder()
                .url("${config.chatBaseUrl}/models")
                .header("authorization", "Bearer ${config.apiKey}")
                .get()
                .build()
            http.newCall(request).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body?.string().orEmpty()
                json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.contentOrNull }
                    .filterNot { id -> id.contains("embed") || id.contains("whisper") || id.contains("tts") || id.contains("dall") }
                    .sorted()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Model ids this key may call, used only to make a 404 actionable. */
    internal fun geminiModels(config: ProviderConfig): List<String> {
        val request = Request.Builder()
            .url("${config.geminiBaseUrl}/v1beta/models?pageSize=1000")
            .header("x-goog-api-key", config.apiKey)
            .get()
            .build()
        return try {
            http.newCall(request).execute().use { res ->
                if (!res.isSuccessful) return emptyList()
                val body = res.body?.string().orEmpty()
                json.parseToJsonElement(body).jsonObject["models"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonObject }
                    .filter { model ->
                        model["supportedGenerationMethods"]?.jsonArray
                            ?.any { it.jsonPrimitive.contentOrNull == "generateContent" } == true
                    }
                    .mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/") }
                    // TTS, embedding and image models list generateContent but cannot answer a
                    // chat prompt; picking one is the 400 the user sees. Keep the chat ones only.
                    .filterNot { id ->
                        listOf("tts", "embedding", "embed", "imagen", "veo", "aqa", "image").any { it in id }
                    }
                    .distinct()
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** The parts of an OpenAI chat request vendors disagree about, and the fixes for each. */
    private data class ChatParams(
        val temperature: Boolean = true,
        val tokenField: String = "max_tokens",
        val stream: Boolean = true,
    )

    /**
     * OpenAI's schema as copied by most vendors. The edges differ: reasoning models reject
     * `temperature` and want `max_completion_tokens`, some gateways answer one JSON document
     * instead of SSE, and Azure wants an api-key header. Every 400 that names one of those is
     * retried with that parameter fixed, so one card works across vendors.
     */
    private fun openAiCompatible(config: ProviderConfig, system: String, turns: List<ChatTurn>, onDelta: (String) -> Unit): String {
        var params = ChatParams()
        var last: ProviderException? = null
        repeat(4) {
            try {
                val text = sendChat(config, system, turns, params)
                onDelta(text)
                return text
            } catch (e: ProviderException) {
                last = e
                if (e.statusCode == 401 || e.statusCode == 403 || e.statusCode == 429) throw e
                val message = e.message.orEmpty().lowercase()
                params = when {
                    "temperature" in message && params.temperature -> params.copy(temperature = false)
                    "max_completion_tokens" in message && params.tokenField == "max_tokens" ->
                        params.copy(tokenField = "max_completion_tokens")
                    "max_tokens" in message && params.tokenField == "max_completion_tokens" ->
                        params.copy(tokenField = "max_tokens")
                    "stream" in message && params.stream -> params.copy(stream = false)
                    "empty answer" in message && params.stream -> params.copy(stream = false)
                    else -> throw e
                }
            }
        }
        throw last ?: ProviderException("The provider did not answer.")
    }

    private fun sendChat(config: ProviderConfig, system: String, turns: List<ChatTurn>, params: ChatParams): String {
        val body = buildJsonObject {
            put("model", config.effectiveModel)
            if (params.stream) put("stream", true)
            if (params.temperature) put("temperature", config.temperature)
            put(params.tokenField, config.maxTokens)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", system)
                })
                turns.forEach { turn ->
                    add(buildJsonObject {
                        put("role", if (turn.fromUser) "user" else "assistant")
                        put("content", turn.text)
                    })
                }
            })
        }
        val request = Request.Builder()
            .url("${config.chatBaseUrl}/chat/completions")
            .header("Authorization", "Bearer ${config.apiKey}")
            .header("accept", if (params.stream) "text/event-stream" else "application/json")
            .apply {
                // Azure accepts the key as a bearer token or in its own header; send both.
                if (config.isAzure) header("api-key", config.apiKey)
                // OpenRouter's optional attribution headers; other hosts ignore them.
                if (config.kind == ProviderKind.OPENROUTER) {
                    header("HTTP-Referer", "https://khaleejilens.app")
                    header("X-Title", "KhaleejiLens")
                }
            }
            .post(body.toString().toRequestBody(JSON))
            .build()
        return if (params.stream) {
            stream(request) { obj -> contentOf(obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject) }
        } else {
            plain(request)
        }
    }

    /** `delta.content` for a stream chunk, `message.content` for a whole body, `text` for legacy hosts. */
    private fun contentOf(choice: JsonObject?): String? {
        val picked = choice ?: return null
        return (picked["delta"] as? JsonObject)?.get("content")?.jsonPrimitive?.contentOrNull
            ?: (picked["message"] as? JsonObject)?.get("content")?.jsonPrimitive?.contentOrNull
            ?: picked["text"]?.jsonPrimitive?.contentOrNull
    }

    /** Non-streaming call: some gateways ignore `stream` and answer with one JSON document. */
    private fun plain(request: Request): String {
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw ProviderException("Network error: ${e.message ?: "unknown"}. Check your connection.", cause = e)
        }
        response.use { res ->
            if (!res.isSuccessful) throw httpError(res, request.url.toString())
            val body = res.body?.string().orEmpty()
            val obj = try {
                json.parseToJsonElement(body).jsonObject
            } catch (_: Exception) {
                throw ProviderException("The provider answered in an unknown format. Check the base URL.")
            }
            obj["error"]?.let { error ->
                val message = (error as? JsonObject)?.get("message")?.jsonPrimitive?.contentOrNull
                    ?: error.jsonPrimitive.contentOrNull
                throw ProviderException(message ?: "Provider returned an error.", 400)
            }
            val choice = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            val finish = choice?.get("finish_reason")?.jsonPrimitive?.contentOrNull
            val text = contentOf(choice)?.trim().orEmpty()
            if (text.isBlank()) {
                throw ProviderException(
                    when (finish) {
                        "length" -> "The answer ran out of tokens before any text. Raise Max tokens in Settings or shorten the input."
                        "content_filter" -> "The provider refused this text (content filter)."
                        else -> "The provider returned an empty answer."
                    },
                )
            }
            return text
        }
    }

    /** Server-sent events: accumulate the full answer while reporting each delta. */
    private fun stream(request: Request, extractDelta: (JsonObject) -> String?): String {
        val response = try {
            http.newCall(request).execute()
        } catch (e: IOException) {
            throw ProviderException("Network error: ${e.message ?: "unknown"}. Check your connection.", cause = e)
        }
        response.use { res ->
            if (!res.isSuccessful) throw httpError(res, request.url.toString())
            val builder = StringBuilder()
            var finishReason: String? = null
            val source = res.body?.source() ?: throw ProviderException("Empty response from provider.")
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                if (!line.startsWith("data:")) continue
                val payload = line.removePrefix("data:").trim()
                if (payload.isEmpty() || payload == "[DONE]") continue
                val obj = try {
                    json.parseToJsonElement(payload).jsonObject
                } catch (_: Exception) {
                    continue
                }
                obj["error"]?.let { error ->
                    val message = error.jsonObject["message"]?.jsonPrimitive?.contentOrNull
                    throw ProviderException(message ?: "Provider returned an error.")
                }
                obj["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull?.let { reason ->
                    throw ProviderException("The provider blocked this request ($reason). Rephrase the text.", 400)
                }
                obj["candidates"]?.jsonArray?.firstOrNull()?.jsonObject?.let { candidate ->
                    candidate["finishReason"]?.jsonPrimitive?.contentOrNull?.let { finishReason = it }
                }
                extractDelta(obj)?.let(builder::append)
            }
            val text = builder.toString().trim()
            if (text.isBlank()) {
                throw ProviderException(
                    when (finishReason) {
                        "MAX_TOKENS" -> "The answer ran out of tokens before any text. Raise Max tokens in Settings or shorten the input."
                        "SAFETY", "RECITATION", "BLOCKLIST", "PROHIBITED_CONTENT" -> "The provider refused this text ($finishReason)."
                        else -> "The provider returned an empty answer."
                    },
                )
            }
            return text
        }
    }

    private fun httpError(res: Response, requestUrl: String): ProviderException {
        val body = try {
            res.body?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
        val message = try {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.let { err ->
                if (err is JsonObject) err["message"]?.jsonPrimitive?.contentOrNull else err.jsonPrimitive.contentOrNull
            } ?: obj["message"]?.jsonPrimitive?.contentOrNull
        } catch (_: Exception) {
            body.take(240)
        }
        // Host and path only: the query string can carry a key.
        val where = runCatching {
            val uri = java.net.URI(requestUrl.substringBefore('?'))
            "${uri.host}${uri.path.orEmpty()}"
        }.getOrElse { requestUrl.substringBefore('?') }
        val detail = message?.trim().orEmpty()
        val friendly = when (res.code) {
            400 -> "Provider rejected the request (400): ${detail.ifBlank { "check the model name, base URL and key" }}"
            401, 403 -> "The API key was rejected (${res.code}). Check the key and that it is allowed for this model."
            404 -> "Model or endpoint not found (404) at $where" + if (detail.isNotBlank()) ": $detail" else ". Check the model name and base URL."
            429 -> "Rate limited or out of quota (429). Wait a moment or check your provider plan."
            in 500..599 -> "The provider is having trouble (${res.code}). Try again."
            else -> "Provider error ${res.code} at $where: ${detail}"
        }
        return ProviderException(friendly, res.code)
    }

    companion object {
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(150, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}

class ProviderRegistry(private val providers: HttpProviders) {
    /** Model ids the given key may call; used by the settings picker. */
    suspend fun listModels(config: ProviderConfig): List<String> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { providers.listModels(config) }

    /** The model list plus what each model costs and what the key itself may spend. */
    suspend fun loadCatalog(config: ProviderConfig): ModelCatalog =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { providers.loadCatalog(config) }

    suspend fun geminiModels(config: ProviderConfig): List<String> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { providers.geminiModels(config) }

    /** A multi-turn chat with the configured provider, used by the chat box. */
    suspend fun chat(
        config: ProviderConfig,
        system: String,
        turns: List<ChatTurn>,
        onDelta: (String) -> Unit = {},
    ): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        providers.chat(config, system, turns, onDelta)
    }

    fun providerFor(kind: ProviderKind): TranslationProvider = object : TranslationProvider {
        override val kind: ProviderKind = kind
        override suspend fun complete(
            config: ProviderConfig,
            system: String,
            user: String,
            onDelta: (String) -> Unit,
        ): String {
            try {
                return providers.complete(config.copy(kind = kind), system, user, onDelta)
            } catch (e: CancellationException) {
                throw e
            }
        }
    }
}
