# Decisions

## 2026-12-03 — Gemini requests degrade instead of failing on a rejected parameter

**Context:** Gemini answered `400 Request contains an invalid argument` to a translation with a
model the key lists. The family rules disagree: Gemini 3 models reject `temperature` and
`thinkingBudget` (they want `thinkingLevel`), Gemma models reject `systemInstruction`, and TTS
models appear in `/models` but cannot answer a chat prompt. The error body names no field.

**Decision:** `HttpProviders.geminiBodies` returns five request bodies from fullest to most
compatible; `gemini()` tries them in order and stops at the first success. Only 400/404 retry,
and only if no token was streamed yet. The (model, stage) that worked is cached per base URL,
model and key hash. If every stage fails, the client tries the replacement id named in the body,
then up to two chat models from the key's own `/models` list. The picker hides `tts`,
`embedding`, `embed`, `imagen`, `veo`, `aqa` and `image` models.

**Consequence:** One bad knob costs a retry, not the answer, and a key whose selected alias is
retired still translates. Errors keep the real HTTP status and name the models tried; they no
longer claim 404 for a 400.

## 2026-12-03 — Alternatives are a fixed tier ladder, and the prompt pack follows the target dialect

**Context:** Users compared the result screen with Google Translate, which lists several ways to
say the same line. A model left to itself labels those rows freely ("Pro", "idiomatic", "to an
elder", or nothing), which cannot drive a stable UI.

**Decision:** `TranslationResult.alternatives` holds `TranslationVariant(text, arabizi, tier,
note)`. `tier` is one of `TranslationVariant.TIERS` (standard, local, polite, pro, slang,
classic, formal); `ResultParser.normalizeTier` folds whatever label the model wrote onto that
ladder, and an unrecognised label stays blank so the UI shows no chip instead of guessing. Rows
that repeat `primary` after diacritic/punctuation folding are dropped, and the list is capped at
8. Both prompt builders (Gulf and world languages) ask for 4 to 6 tiered rewrites each call.

`TranslationRepository` now selects the prompt pack with `packs.get(request.target.id)` and falls
back to `gulf`, so per-dialect packs (`najdi`, `omani`, …) actually reach the prompt; before, the
Gulf pack was hardcoded for every target.

**Consequence:** The result screen can group and label alternatives without trusting model
wording, and adding a dialect pack is adding one JSON file under `assets/prompts/dialects/`.

## 2026-12-03 — One responsive column, wrapping chips, and cost badges on every provider

**Context:** A 360 dp screenshot showed four squeezed rows: the "translate into" card cut to
"Emir… / United …", gender chips clipped at the card edge, the result card's confidence badge
collapsed into a one-letter column, and the view chips (Dialect / Harakat / Arabizi / MSA) cut
off. All four came from layout, not data: a fixed 50/50 row, chip rows that scrolled instead of
wrapping, and a trailing badge measured before a long unbounded `Text`.

**Decision:** `ReadableWidth` (680 dp) in `ui/components/Common.kt` caps and centres the
Translate, Wordbook and Settings `LazyColumn`s (`wrapContentWidth(CenterHorizontally)` then
`widthIn`), so phones are full width and tablets/landscape do not stretch rows. The source and
target selectors stack below 420 dp (`BoxWithConstraints`) and sit 0.38/0.62 side by side above
it. Every chip group uses `FlowRow`, and in a `Row` a long label takes `Modifier.weight(1f)` so
trailing chips keep their intrinsic width.

`ProviderKind.access` returns a `ProviderAccess` (Free, Free tier, Paid, Local, Your key) shown
as a pill beside each company in Settings, and `ProviderKind.sampleTitle` names a model under it;
OpenRouter ids ending in `:free` get a Free badge in the model list. A new enum entry must be
added to the `when` in `access`, which the compiler enforces.

**Consequence:** Adding a screen means wrapping its list in `ReadableWidth` and using `FlowRow`,
not a scrolling chip row; the cost of a company is visible before a key is entered.
