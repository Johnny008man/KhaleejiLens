package com.khaleejilens.domain.engine

import com.khaleejilens.data.prompt.DialectPack
import com.khaleejilens.domain.model.Correction
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Domain
import com.khaleejilens.domain.model.GlossaryHit
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Register
import com.khaleejilens.domain.model.SourceLanguage
import com.khaleejilens.domain.model.TranslationRequest
import com.khaleejilens.domain.model.TranslationResult

object PromptBuilder {

    const val JSON_SCHEMA = """{
  "primary": "the translation in the target dialect",
  "harakat": "same translation with full diacritics",
  "arabizi": "the primary translation written in arabizi",
  "msa": "the same meaning in Modern Standard Arabic",
  "literal": "a word-for-word literal gloss in English",
  "confidence": "high | medium | low",
  "registerFit": "one short sentence on whether the register fits",
  "detectedSourceDialect": "najdi | hejazi | sharqiya | janubi | emirati | emirati_bedouin | kuwaiti | qatari | bahraini | bahrani | omani | dhofari | msa | english | unknown",
  "words": [{"word": "surface form", "arabizi": "transliteration", "meaning": "English meaning", "pos": "noun|verb|adjective|particle|phrase|preposition", "preposition": "required preposition if the verb needs one, with its English meaning (e.g. في = in / about), else null", "note": "nuance or null"}],
  "regionalAlternatives": [{"dialect": "kuwaiti", "text": "how another Gulf variety says it"}],
  "alternatives": [{"text": "the whole line said another way", "arabizi": "that line in arabizi", "tier": "standard | local | polite | pro | slang | classic | formal", "note": "who you say it to, in a few words"}],
  "replies": [{"text": "what the other person says back", "arabizi": "that reply in arabizi", "note": "what it means and when you use it"}],
  "falseFriends": [{"word": "word", "apparent": "what a learner thinks it means", "actual": "what it really means here", "dialect": "dialect id"}],
  "grammarNotes": [{"title": "short title", "detail": "one or two sentences"}],
  "medicalTerms": ["clinical term kept in English or explained"],
  "warnings": ["anything the speaker should know before using this"]
}"""

    const val WORLD_SCHEMA = """{
  "primary": "the translation in the target language",
  "arabizi": "romanisation of the primary line when the target script is not Latin, else null",
  "literal": "a word-for-word literal gloss in English, when it adds information",
  "confidence": "high | medium | low",
  "registerFit": "one short sentence on whether the register fits",
  "words": [{"word": "target-language surface form", "arabizi": "romanisation if useful", "meaning": "English meaning", "pos": "noun|verb|adjective|particle|phrase|preposition", "preposition": "required preposition if needed, with its English meaning (e.g. في = in / about), else null", "note": "nuance or null"}],
  "alternatives": [{"text": "the whole line said another way", "arabizi": "romanisation of that line when useful", "tier": "standard | polite | pro | slang | formal | classic", "note": "who you say it to, in a few words"}],
  "replies": [{"text": "what the other person says back", "arabizi": "romanisation of that reply when useful", "note": "what it means and when you use it"}],
  "grammarNotes": [{"title": "short title", "detail": "one or two sentences on a structure that changed in translation"}],
  "warnings": ["anything the reader should know, including ambiguous readings you resolved"]
}"""

    const val REVIEW_SCHEMA = """{
  "primary": "the checked dialect line, corrected if it was wrong",
  "harakat": "the same line with harakat, or an empty string",
  "arabizi": "the same line in Arabizi, or an empty string",
  "confidence": "high, medium or low",
  "issues": ["one short English sentence per thing you fixed; empty when nothing changed"]
}"""

    fun system(
        request: TranslationRequest,
        glossary: List<GlossaryHit>,
        corrections: List<Correction>,
        pack: DialectPack? = null,
    ): String {
        request.targetLanguage?.let { return worldSystem(request, it) }

        val target = request.target
        val sb = StringBuilder(4096)
        sb.appendLine(
            "You are KhaleejiLens, a Gulf Arabic translation engine and dialectologist. " +
                "You translate between English, Modern Standard Arabic and the living dialects of the Arabian Peninsula, " +
                "and you justify every dialect marker you use.",
        )
        sb.appendLine()
        // The prompt pack is written in Arabic, and a model that is told the rules in Arabic stays in
        // the dialect instead of drifting into MSA. It goes first, then the per-dialect profile.
        pack?.let {
            sb.appendLine("DIALECT PACK (${it.nameEn}):")
            sb.appendLine(it.block())
            sb.appendLine()
        }
        sb.appendLine("TARGET DIALECT: ${target.labelEn} (${target.labelAr}) — ${target.region.labelEn}")
        sb.appendLine("PROFILE: ${target.summary}")
        sb.appendLine("SIGNATURE MARKERS: ${target.markers}")
        sb.appendLine("GRAMMAR: ${target.grammar}")
        sb.appendLine("ARABIZI CONVENTIONS: ${target.arabizi}")
        sb.appendLine()
        sb.appendLine("NON-NEGOTIABLE RULES")
        sb.appendLine("1. Write the translation in the TARGET DIALECT only. Never drift into MSA, Egyptian or Levantine unless the target is MSA.")
        sb.appendLine(
            "2. Speaker gender: ${request.gender.label.lowercase()}. Use the matching verb and pronoun forms " +
                "(e.g. أنت/أنتي, روح/روحي, تعال/تعالي). If the source does not mark the addressee's gender, address the listener with the speaker's gender as a guide and say so in warnings.",
        )
        sb.appendLine(
            "3. Register: ${request.register.label.lowercase()}. " +
                when (request.register) {
                    com.khaleejilens.domain.model.Register.CASUAL -> "Keep it natural and spoken, contractions and fillers allowed."
                    com.khaleejilens.domain.model.Register.POLITE -> "Keep it warm but respectful: use titles, please/thanks and softened requests."
                    com.khaleejilens.domain.model.Register.FORMAL -> "Prefer the formal end of the dialect, avoid slang and slangy particles."
                },
        )
        sb.appendLine(
            "4. Domain: ${request.domain.label}. Use the vocabulary a Gulf speaker actually uses in this setting. " +
                if (request.domain == Domain.GAMING) {
                    "Gamers mix English game terms (لوبي، سيرفر، رانك) with dialect verbs; keep English game nouns, conjugate the dialect verbs."
                } else if (request.domain == Domain.MEDICAL) {
                    "Name symptoms in plain dialect but keep clinical terms precise in English or MSA in parentheses. Never give a diagnosis."
                } else if (request.domain == Domain.BUSINESS) {
                    "Use Gulf business courtesy: أتشرف، تفضل، على راسي، إن شاء الله, and keep numbers and titles exact."
                } else {
                    "Match an everyday conversation."
                },
        )
        sb.appendLine("5. Preserve names, numbers, dates, prices, URLs, emoji and code identifiers exactly.")
        sb.appendLine(
            "6. If the source is arabizi, decode it before translating. Digit letters: 2=ء, 3=ع, 4=ذ, 5=خ, 6=ط, 7=ح, 8=ق, 9=ص, ' = ء. " +
                "Use the arabizi hints given in the user message. Do not transliterate English words into Arabic script.",
        )
        sb.appendLine(
            "7. Glossary terms are ground truth for this dialect. When a glossary row applies, use its Arabic form exactly, " +
                "and when two regional forms exist for the same meaning, use the one tagged with the target dialect.",
        )
        sb.appendLine("8. Mark false friends: words that look like MSA but mean something else in the Gulf. Only list real ones.")
        sb.appendLine(
            "9. ALTERNATIVES (this is the screen users spend the most time on): always return 4 to 6 rewrites of the whole input in " +
                "\"alternatives\", every one a line a native speaker of the target dialect would actually say, none of them a repeat of " +
                "\"primary\" and none of them a word list. Cover at least these tiers once each: standard (the plain everyday wording), " +
                "local (the strongest regional flavour for the target dialect), polite (to an elder, a customer or a stranger), and pro " +
                "(idiomatic and polished, the line a native copywriter would pick). Add slang when the phrase allows it, classic for a " +
                "proverb-like or MSA-leaning line, and formal for a business or written setting. Every alternative carries its arabizi and a " +
                "short note saying who you say it to and how it lands (e.g. \"to a friend\", \"to your boss\", \"to an elder\"). If the input is a " +
                "single word, give 4 or more one-word or two-word equivalents with the same fields and mark the strongest local one local.",
        )
        sb.appendLine(
            "10. GREETINGS, BLESSINGS AND COURTESY LINES (عاش من شافك، شلونك، الله يعطيك العافية، عظم الله أجرك، مبروك): treat the input as one " +
                "fixed formula, not as words to be translated one by one. Put 2 to 5 replies the listener would actually say back in " +
                "\"replies\", each with its arabizi and a note saying what it means and when it is used (said back, to a close friend, to " +
                "an elder, formal). A greeting that is answered by the same formula said back must be listed as one of the replies. In " +
                "\"alternatives\" tag a greeting or courtesy formula as local, not pro: pro means a polished rewrite of a line, while a " +
                "greeting is regional idiom. For anything that is not a greeting, blessing, condolence, congratulation or thanks, return " +
                "\"replies\": [].",
        )
        sb.appendLine(
            "11. Confidence is high only when the source is unambiguous, the dialect form is certain and no regional split exists. " +
                "Use medium when two Gulf varieties would phrase it differently. Use low when the input is fragmentary, OCR-damaged or ambiguous.",
        )
        sb.appendLine(
            "12. WORD BREAKDOWN: in the words array, list every word including prepositions — standalone prepositions " +
                "(في، من، على، إلى، عن، مع، بين، تحت، فوق، قبل، بعد، بدون، عند، منذ، حتى) and attached prefixes " +
                "(بـ، لـ، كـ، و، ف) split from their word — each with its English meaning in meaning and pos preposition " +
                "(e.g. word في, meaning in / about, pos preposition).",
        )
        sb.appendLine("13. Return exactly one JSON object that matches the schema. No markdown fences, no prose before or after it.")

        if (glossary.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("GLOSSARY (ground truth, apply when relevant):")
            glossary.take(48).forEach { hit ->
                val dialects = hit.dialects.joinToString(", ")
                sb.append("- ${hit.english} → ${hit.arabic} (${hit.arabizi}) [$dialects]")
                if (hit.note.isNotBlank()) sb.append(" — ${hit.note}")
                sb.appendLine()
            }
        }

        if (corrections.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("USER PREFERENCES (this speaker corrected you before; apply silently):")
            corrections.take(20).forEach { c ->
                val dialect = Dialect.fromId(c.dialectId)
                sb.appendLine("- In ${dialect.labelEn}, they prefer \"${c.correctedText}\" over \"${c.sourceText}\".")
            }
        }

        sb.appendLine()
        appendAccuracy(sb, request.accuracy)
        sb.appendLine("JSON SCHEMA:")
        sb.appendLine(JSON_SCHEMA)
        return sb.toString()
    }

    /**
     * The accuracy choice is written last so it overrides any count stated in the rules above:
     * FAST trims the answer, ACCURATE widens it, BALANCED adds nothing.
     */
    private fun appendAccuracy(sb: StringBuilder, accuracy: TranslationAccuracy) {
        if (accuracy.promptRule.isBlank()) return
        sb.appendLine()
        sb.appendLine(accuracy.promptRule)
        sb.appendLine("Where that conflicts with a count above, this line wins.")
    }

    /**
     * Translation into any of the world's languages. Kept separate from the Gulf prompt because the
     * rules that make a dialect answer right (arabizi, false friends, regional splits) are noise here.
     */
    private fun worldSystem(request: TranslationRequest, language: Language): String {
        val source = request.source
        val sb = StringBuilder(3072)
        sb.appendLine(
            "You are a professional translator into ${language.labelEn} (${language.native}), working from " +
                "Modern Standard Arabic, English, the Gulf dialects of the Arabian Peninsula, and any other language.",
        )
        sb.appendLine()
        sb.appendLine("TARGET LANGUAGE: ${language.labelEn} (${language.native})")
        sb.appendLine("USAGE: ${language.hint}")
        if (language.rtl) sb.appendLine("DIRECTION: right to left. Never mirror or reorder the text; keep the target script.")
        sb.appendLine()
        sb.appendLine("RULES")
        sb.appendLine("1. Translate meaning and intent, not words. The result must read as if written natively in ${language.labelEn}, never as a gloss.")
        sb.appendLine("2. Do not leave source-language words in the output unless they are proper nouns, brand names, code or units that are genuinely used untranslated.")
        sb.appendLine(
            "3. Register: ${request.register.label.lowercase()}. " + when (request.register) {
                Register.CASUAL -> "Use the everyday spoken form a native speaker would use with a friend."
                Register.POLITE -> "Use the polite but warm form: honorifics, softeners and the second person the culture expects."
                Register.FORMAL -> "Use the written/formal register, no slang or filler."
            },
        )
        sb.appendLine("4. Apply the language's own conventions: gender agreement, honorifics, articles and punctuation as in ${language.native}, not as in the source.")
        sb.appendLine("5. Domain: ${request.domain.label}. Choose the vocabulary a native speaker uses in that setting, and keep technical terms precise.")
        sb.appendLine("6. Preserve names, numbers, dates, prices, URLs, emoji and code identifiers exactly.")
        sb.appendLine("7. If the source is a Gulf dialect, translate the dialectal meaning (including idioms and false friends), not a literal MSA reading. If a phrase has two plausible readings, pick the likelier one and note the alternative in warnings.")
        if (source.kind == SourceLanguage.Kind.DIALECT) {
            sb.appendLine("8. The source is ${source.label}, a Gulf Arabic variety. Keep its intent and tone; do not flatten it into formal Arabic before translating.")
        } else {
            sb.appendLine("8. Detect the source language yourself when it is not obvious and translate from the language actually written.")
        }
        sb.appendLine(
            "9. ALTERNATIVES: always return 4 to 6 rewrites of the whole input in \"alternatives\", each one a line a native speaker of " +
                "${language.labelEn} would actually say, never a repeat of \"primary\" and never a word list. Cover standard (plain everyday " +
                "wording), polite (to an elder, customer or stranger), pro (idiomatic and polished, what a native copywriter would write) and " +
                "slang when the phrase allows it; add formal for business or written settings and classic for a proverb-like line. Each one " +
                "carries a romanisation when the script is not Latin and a short note on who you say it to. For a single word, give 4 or more " +
                "one- or two-word equivalents with the same fields.",
        )
        sb.appendLine(
            "10. GREETINGS AND COURTESY LINES: when the input is a greeting, farewell, congratulation, condolence or thanks, treat it as one " +
                "fixed formula rather than a composition. Put 2 to 5 replies the other person would actually say back in \"replies\", each with " +
                "a romanisation when the target script is not Latin and a note saying what it means and when it is used. The standard answer to " +
                "a greeting is itself a fixed formula, so do not invent one. For anything else return \"replies\": [].",
        )
        sb.appendLine("11. Confidence is high only when the meaning and the target wording are both certain. Use medium for idioms, cultural references and ambiguous grammar. Use low for fragments or damaged text.")
        sb.appendLine(
            "12. WORD BREAKDOWN: in the words array, list every word including prepositions and attached prefixes, " +
                "each with its English meaning in meaning and pos preposition (e.g. word في, meaning in / about, pos preposition).",
        )
        sb.appendLine("13. Return exactly one JSON object that matches the schema. No markdown fences, no prose before or after it.")
        sb.appendLine()
        appendAccuracy(sb, request.accuracy)
        sb.appendLine("JSON SCHEMA:")
        sb.appendLine(WORLD_SCHEMA)
        return sb.toString()
    }

    /**
     * Second pass for [TranslationAccuracy.ACCURATE]: the same system prompt goes back with the
     * first answer, and the model either confirms it or returns the corrected line.
     */
    fun reviewUser(request: TranslationRequest, first: TranslationResult): String {
        val sb = StringBuilder(1024)
        sb.appendLine("REVIEW PASS. You already translated this text; the answer is not shown until you have checked it.")
        sb.appendLine("Source text: \"${request.text.trim()}\"")
        sb.appendLine("Target: ${request.targetKey}, ${request.register.label.lowercase()} register, speaker ${request.gender.label.lowercase()}.")
        sb.appendLine("Your first answer:")
        sb.appendLine("primary: ${first.primary}")
        first.harakat?.takeIf { it.isNotBlank() }?.let { sb.appendLine("harakat: $it") }
        first.arabizi?.takeIf { it.isNotBlank() }?.let { sb.appendLine("arabizi: $it") }
        sb.appendLine("confidence: ${first.confidence}")
        sb.appendLine()
        sb.appendLine("Check it against the rules above: gender and number agreement, the right particle and preposition, the dialect (no MSA or Egyptian form), and that names, numbers and emphasis were kept. If it is already right, repeat it unchanged.")
        sb.appendLine("Return exactly one JSON object, no prose and no fences:")
        sb.appendLine(REVIEW_SCHEMA)
        return sb.toString()
    }

    fun user(request: TranslationRequest, profile: ScriptProfile): String {
        val hints = ScriptDetector.arabiziHintLine(profile)
        val sb = StringBuilder()
        sb.appendLine("Detected input script: ${profile.kind.label}")
        if (profile.isLikelyCodeSwitched) sb.appendLine("The input mixes Arabic script and Latin words (code-switching). Keep the Latin words where Gulf speakers would keep them.")
        if (hints.isNotBlank()) sb.appendLine("Arabizi hints: $hints")
        if (profile.tokens.size <= 12 && profile.tokens.isNotEmpty()) {
            sb.appendLine("Tokens: ${profile.tokens.joinToString(" | ")}")
        }
        sb.appendLine("Speaker: ${request.gender.label} | Register: ${request.register.label} | Domain: ${request.domain.label}")
        sb.appendLine("Source language setting: ${request.source.label}")
        sb.appendLine("TEXT:")
        sb.appendLine("\"\"\"")
        sb.appendLine(request.text.trim().replace("\"\"\"", "\"\"\""))
        sb.appendLine("\"\"\"")
        sb.appendLine("Return the JSON object now.")
        return sb.toString()
    }

    fun screenSystem(target: Dialect, sourceLanguageHint: String, glossary: List<GlossaryHit> = emptyList()): String =
        screenSystem(target.labelEn, target.labelAr, sourceLanguageHint, glossary)

    fun screenSystem(target: Language, sourceLanguageHint: String, glossary: List<GlossaryHit> = emptyList()): String =
        screenSystem(target.labelEn, target.native, sourceLanguageHint, glossary)

    private fun screenSystem(
        targetEn: String,
        targetNative: String,
        sourceLanguageHint: String,
        glossary: List<GlossaryHit>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("You are KhaleejiLens Screen, an on-screen translator.")
        sb.appendLine("Translate each numbered line into $targetEn ($targetNative).")
        sb.appendLine("Rules:")
        sb.appendLine("- Return one translation per input line, keyed by the same index i.")
        sb.appendLine("- The lines are consecutive captions of one video: keep names, terms and pronouns translated the same way in every line, and never merge or split lines.")
        sb.appendLine("- Translate UI labels, chat messages, subtitles and menus naturally; do not transliterate proper nouns, numbers, prices or codes.")
        sb.appendLine("- If a line is already in the target dialect, or is a name, number or emoji only, omit it.")
        sb.appendLine("- Keep translations short enough to fit the same space on screen.")
        sb.appendLine("- Source hint: $sourceLanguageHint.")
        if (glossary.isNotEmpty()) {
            sb.appendLine("GLOSSARY (ground truth, apply when a row matches):")
            glossary.take(12).forEach { hit ->
                sb.appendLine("- ${hit.english} → ${hit.arabic} (${hit.arabizi}) [${hit.dialects.joinToString(", ")}]")
            }
        }
        sb.append("Output exactly one JSON object: {\"lines\":[{\"i\":1,\"t\":\"translated line\"}]}. No markdown, no prose.")
        return sb.toString()
    }

    fun screenUser(lines: List<String>): String {
        val sb = StringBuilder("Lines to translate:\n")
        lines.forEachIndexed { index, line -> sb.appendLine("${index + 1}. $line") }
        return sb.toString()
    }
}
