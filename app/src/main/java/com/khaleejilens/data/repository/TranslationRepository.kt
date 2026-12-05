package com.khaleejilens.data.repository

import com.khaleejilens.data.db.CorrectionEntity
import com.khaleejilens.data.db.CorrectionDao
import com.khaleejilens.data.db.HistoryDao
import com.khaleejilens.data.db.HistoryEntry
import com.khaleejilens.data.db.KhaleejiDatabase
import com.khaleejilens.data.provider.ProviderConfig
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.provider.ProviderKind
import com.khaleejilens.data.provider.ProviderRegistry
import com.khaleejilens.data.provider.TranslationProvider
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.PromptBuilder
import com.khaleejilens.domain.engine.ResultParser
import com.khaleejilens.domain.engine.ScriptDetector
import com.khaleejilens.domain.model.Correction
import com.khaleejilens.domain.model.GlossaryHit
import com.khaleejilens.domain.model.SourceLanguage
import com.khaleejilens.domain.model.TranslationRequest
import com.khaleejilens.domain.model.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TranslationRepository @Inject constructor(
    private val database: KhaleejiDatabase,
    private val settings: SettingsRepository,
    private val providers: ProviderRegistry,
    private val packs: com.khaleejilens.data.prompt.DialectPacks,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val lastCall = Mutex()
    private var lastKey: String = ""
    private var lastValue: TranslationResult? = null

    val history: Flow<List<HistoryEntry>> = database.historyDao().observeRecent()

    fun providerFor(kind: ProviderKind): TranslationProvider = providers.providerFor(kind)

    suspend fun correctionsFor(dialectId: String): List<Correction> =
        database.correctionDao().recent(dialectId, 20).map { it.toDomain() }

    /** Cached result for the exact text and dialect, so repeats cost nothing. */
    suspend fun cached(text: String, target: String): TranslationResult? {
        val row = database.historyDao().find(text.trim(), target) ?: return null
        return decode(row.payload)?.copy(fromCache = true)
    }

    suspend fun translate(
        request: TranslationRequest,
        glossary: List<GlossaryHit>,
        corrections: List<Correction>,
        config: ProviderConfig,
        onDelta: (String) -> Unit = {},
    ): TranslationResult {
        val profile = ScriptDetector.detect(request.text)
        val pack = packs.get(request.target.id) ?: packs.gulf()
        val system = PromptBuilder.system(request, glossary, corrections, pack)
        val user = PromptBuilder.user(request, profile)
        val start = System.currentTimeMillis()
        val raw = providers.providerFor(config.kind).complete(config, system, user) { partial ->
            onDelta(partial)
        }
        val elapsed = System.currentTimeMillis() - start
        val result = ResultParser.parse(raw, request, config.effectiveModel, elapsed)
            ?: throw ProviderException("Could not read the answer from ${config.kind.label}. Try again or switch model.")
        val hydrated = result.copy(
            sourceText = request.text.trim(),
            targetDialect = request.targetKey,
            detectedSourceDialect = result.detectedSourceDialect,
            harakat = result.harakat.takeIf { request.includeHarakat },
        ).let { if (request.accuracy.reviewsAnswer) reviewed(request, config, system, it) else it }
        persist(hydrated)
        return hydrated
    }

    /**
     * [TranslationAccuracy.ACCURATE] second pass: the same rules go back with the first answer and
     * the model either confirms it or returns the corrected line. A failed review never loses the
     * translation — the first answer is returned untouched.
     */
    private suspend fun reviewed(
        request: TranslationRequest,
        config: ProviderConfig,
        system: String,
        first: TranslationResult,
    ): TranslationResult {
        val user = PromptBuilder.reviewUser(request, first)
        val raw = try {
            providers.providerFor(config.kind)
                .complete(config.copy(temperature = 0.0, maxTokens = 1200), system, user)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return first
        }
        val fix = ResultParser.parseReview(raw) ?: return first
        val corrected = fix.primary.trim()
        if (corrected.isBlank()) return first
        val changed = corrected != first.primary.trim()
        val note = if (changed) {
            "Most accurate mode: the review pass corrected the first answer."
        } else {
            "Most accurate mode: a second pass re-checked this answer."
        }
        return first.copy(
            primary = if (changed) corrected else first.primary,
            harakat = fix.harakat.takeIf { request.includeHarakat } ?: first.harakat,
            arabizi = fix.arabizi?.takeIf { it.isNotBlank() } ?: first.arabizi,
            confidence = fix.confidence ?: first.confidence,
            warnings = (first.warnings + note + fix.issues).distinct(),
        )
    }

    suspend fun translateScreen(
        lines: List<String>,
        targetId: String,
        config: ProviderConfig,
    ): Map<Int, String> {
        if (lines.isEmpty()) return emptyMap()
        val (dialect, language) = resolveTarget(targetId)
        val joined = lines.joinToString(" ")
        val hint = if (com.khaleejilens.domain.engine.ScriptDetector.hasArabic(joined)) {
            "Arabic script on screen; decide the spoken variety from the wording once, not per line"
        } else {
            "Latin script on screen; decide the language once and keep it for the whole batch"
        }
        val glossary = if (language == null) {
            com.khaleejilens.data.glossary.Glossary.forText(joined, dialect.id, 12)
        } else {
            emptyList()
        }
        val system = if (language != null) {
            PromptBuilder.screenSystem(language, hint, glossary)
        } else {
            PromptBuilder.screenSystem(dialect, hint, glossary)
        }
        val user = PromptBuilder.screenUser(lines)
        return lastCall.withLock {
            val raw = providers.providerFor(config.kind).complete(config, system, user)
            ResultParser.parseScreenLines(raw)
        }
    }

    suspend fun saveCorrection(
        requestText: String,
        sourceText: String,
        correctedText: String,
        dialectId: String,
        note: String = "",
    ) {
        database.correctionDao().insert(
            CorrectionEntity(
                requestText = requestText,
                sourceText = sourceText,
                correctedText = correctedText,
                dialectId = dialectId,
                note = note,
            ),
        )
    }

    fun corrections(): Flow<List<Correction>> = database.correctionDao().observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun deleteCorrection(id: Long) = database.correctionDao().delete(id)

    suspend fun clearCorrections() = database.correctionDao().clearAll()

    suspend fun deleteHistory(id: Long) = database.historyDao().delete(id)

    suspend fun clearHistory() = database.historyDao().clear()

    private suspend fun persist(result: TranslationResult) {
        val payload = json.encodeToString(TranslationResult.serializer(), result.copy(fromCache = false))
        database.historyDao().insert(
            HistoryEntry(
                sourceText = result.sourceText,
                primaryText = result.primary,
                targetDialect = result.targetDialect,
                sourceDialect = result.detectedSourceDialect,
                payload = payload,
            ),
        )
    }

    fun decode(payload: String): TranslationResult? = try {
        json.decodeFromString(TranslationResult.serializer(), payload)
    } catch (_: Exception) {
        null
    }

    private fun decodeOrNull(entry: HistoryEntry): TranslationResult? = decode(entry.payload)

    fun lastResult(entry: HistoryEntry): TranslationResult? = decodeOrNull(entry)

    /**
     * Screen capture path: same provider, compact prompt, no history writes (screens are transient).
     */
    suspend fun translateLines(
        lines: List<String>,
        targetId: String,
        config: ProviderConfig,
    ): Map<Int, String> {
        if (config.apiKey.isBlank()) throw ProviderException("Add your API key in Settings to translate the screen.", 401)
        return try {
            translateScreen(lines, targetId, config)
        } catch (e: CancellationException) {
            throw e
        }
    }

    suspend fun translateTextInline(
        text: String,
        targetId: String,
        config: ProviderConfig,
        source: SourceLanguage = SourceLanguage.AUTO,
        accuracy: com.khaleejilens.domain.engine.TranslationAccuracy =
            com.khaleejilens.domain.engine.TranslationAccuracy.BALANCED,
    ): String? {
        val (dialect, language) = resolveTarget(targetId)
        val request = TranslationRequest(
            text = text,
            source = source,
            target = dialect,
            targetLanguage = language,
            includeHarakat = false,
            accuracy = accuracy,
        )
        val glossary = com.khaleejilens.data.glossary.Glossary.forText(text, dialect.id, 12)
        val result = try {
            translate(request, glossary, emptyList(), config)
        } catch (e: CancellationException) {
            throw e
        }
        return result.primary
    }

    fun dedupeKey(text: String): String = text.trim().lowercase()

    /** "l:es" means a world language; anything else is a Gulf dialect id. */
    fun resolveTarget(id: String): Pair<com.khaleejilens.domain.model.Dialect, com.khaleejilens.domain.model.Language?> =
        if (id.startsWith("l:")) {
            com.khaleejilens.domain.model.Dialect.EMIRATI to
                com.khaleejilens.domain.model.Languages.fromId(id.removePrefix("l:"))
        } else {
            com.khaleejilens.domain.model.Dialect.fromId(id) to null
        }

    private fun CorrectionEntity.toDomain(): Correction = Correction(
        id = id,
        requestText = requestText,
        sourceText = sourceText,
        correctedText = correctedText,
        dialectId = dialectId,
        note = note,
        createdAt = createdAt,
    )
}
