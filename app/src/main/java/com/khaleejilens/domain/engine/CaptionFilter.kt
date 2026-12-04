package com.khaleejilens.domain.engine

/** One recognised line and the box it occupied, in pixels of the frame it was read from. */
data class CaptionSpan(
    val text: String,
    val top: Int,
    val bottom: Int,
    val left: Int,
    val right: Int,
)

/**
 * Keeps the captions of a playing video and drops the rest of what OCR finds on a screen.
 *
 * Reading a screen returns the player chrome ("Skip", "Start now", "Swipe to view site"), web
 * addresses, prices, timestamps and product labels ("DDR5", "16GB RAM") as readily as speech.
 * Translating those into a dialect is the noise the transcript should never show, so they are
 * rejected here, before [TranscriptBuffer] sees them.
 */
object CaptionFilter {

    private val domain = Regex(
        "(?i)(https?://|www\\.|\\b[a-z0-9][a-z0-9-]{1,40}\\." +
            "(com|net|org|io|ai|co|me|tv|app|dev|info|ae|sa|qa|kw|bh|om|uk|de|fr|es|ru|in|jp|cn|br)\\b)",
    )
    private val timecode = Regex("^\\s*\\d{1,2}:\\d{2}(:\\d{2})?\\s*$")
    private val viewCount = Regex(
        "(?i)^[\\d.,]+\\s?[kmb]?\\s+(views?|likes?|subscribers?|comments?|watching|shares?)$",
    )
    private val money = Regex("(?i)([£$€]\\s?\\d|\\d+\\s?%|\\b\\d+[.,]\\d{2}\\b)")
    /** "views", "subscribers", "watching": page metadata when a figure sits beside it. */
    private val audienceWord = Regex("(?i)\\b(views?|subscribers?|watching|likes?)\\b")
    private val bareAudience = Regex("^(no )?views?( now)?$|^watching now$")
    private val timeAgo = Regex(
        "^((streamed|premiered) )?\\d+ (second|minute|hour|day|week|month|year)s? ago$",
    )
    private val specToken = Regex(
        "(?i)^(ddr[2-9]|ram|rom|ssd|hdd|nvme|cpu|gpu|rtx|gtx|usb|hdmi|wifi|lte|5g|4k|8k|mp|fps|ghz|mhz|tb|gb|mb)$",
    )
    private val terminal = ".!?…؟،:"

    /** Labels a player or a shop puts on screen; a caption is not one of them. */
    private val uiLabels = setOf(
        "start now", "skip", "skip ad", "skip ads", "skip advertisement", "visit advertiser",
        "swipe to view site", "swipe up", "learn more", "show more", "show less", "see more",
        "see less", "read more", "sign in", "sign up", "log in", "subscribe", "subscribed",
        "join", "share", "save", "like", "dislike", "comment", "comments", "settings",
        "watch later", "add to playlist", "download", "install", "install now", "open", "close",
        "cancel", "ok", "done", "next", "previous", "play", "pause", "mute", "unmute",
        "tap to unmute", "autoplay", "watch on youtube", "advertisement", "ad", "sponsored",
        "more videos", "up next", "recommended", "trending", "shorts", "home", "search",
        "library", "notifications", "menu", "back", "more", "help", "feedback", "report",
        "retry", "refresh", "continue watching", "resume", "replay", "full screen",
        "exit full screen", "picture in picture", "quality", "subtitles", "captions",
        "audio track", "speed", "live", "new", "free", "free trial", "buy now", "shop now",
        "order now", "get started", "get it now", "try free", "try for free", "no thanks",
        "maybe later", "allow", "not now", "got it", "enable", "disable", "turn on", "turn off",
        "accept", "decline", "subscribe now", "like and subscribe",
        "edit", "send", "post", "reply", "follow", "following", "profile", "account",
        "cart", "checkout", "camera", "gallery", "delete", "rename", "copy", "paste",
        "switch camera", "flip camera", "record", "stop recording", "go live", "upload",
    )

    /** True when [raw] reads like a spoken line rather than screen furniture. */
    fun isSpeechLike(raw: String): Boolean {
        val text = raw.replace(Regex("\\s+"), " ").trim()
        if (text.isEmpty()) return false
        if (text.count { it.isLetter() } < 2) return false

        val folded = normalize(text)
        if (folded.isEmpty() || folded in uiLabels) return false
        if (domain.containsMatchIn(text)) return false
        if (timecode.matches(text)) return false
        if (viewCount.matches(folded)) return false
        if (text.contains('|')) return false
        if (looksLikeAudienceCount(text, folded)) return false
        if (money.containsMatchIn(text) && isPriceLine(text)) return false
        if (isShouting(text)) return false
        if (isSpecSheet(text)) return false
        return looksLikeSentence(text)
    }

    /**
     * Picks the caption lines of one frame in reading order. [wholeScreen] drops everything above
     * the lower half, which is where a player keeps its title bar and controls.
     */
    fun select(
        spans: List<CaptionSpan>,
        frameWidth: Int,
        frameHeight: Int,
        wholeScreen: Boolean,
        maxLines: Int = 3,
    ): List<String> {
        if (frameWidth <= 0 || frameHeight <= 0) return emptyList()
        val picked = ArrayList<String>()
        val ordered = spans.sortedWith(compareBy({ it.top }, { it.left }))
        for (span in ordered) {
            if (picked.size >= maxLines) break
            val text = span.text.replace(Regex("\\s+"), " ").trim()
            if (!isSpeechLike(text)) continue
            val centre = ((span.top + span.bottom) / 2.0) / frameHeight
            if (wholeScreen && centre < 0.45) continue
            val width = (span.right - span.left).toFloat() / frameWidth
            if (width < 0.15f && !endsSentence(text)) continue
            picked += text
        }
        return picked
    }

    /**
     * Vertical slice of the frame that can hold captions: the subtitle band at the bottom, or the
     * part below the transcript card. Player chrome lives above it, so cropping here keeps OCR
     * away from titles, ad cards and control rows in the first place.
     */
    fun readingBand(frameHeight: Int, cardBottom: Int, wholeScreen: Boolean): IntRange {
        if (frameHeight <= 1) return 0..0
        val base = if (wholeScreen) {
            cardBottom.coerceIn(0, (frameHeight * 0.65f).toInt())
        } else {
            (frameHeight * 0.64f).toInt()
        }
        // The card is drawn over the video, so a card parked on the subtitle band would be read
        // back as captions; the band starts under it instead.
        val top = maxOf(base, cardBottom.coerceAtMost((frameHeight * 0.9f).toInt()))
        val bottom = if (wholeScreen) frameHeight else (frameHeight * 0.955f).toInt()
        return top..bottom.coerceAtLeast(top + 1).coerceAtMost(frameHeight)
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /**
     * "2.2M views • 4 months ago", "853K views", "4 months ago": the line a player writes under
     * the video. It changes as the page redraws, so it read as captions; it is never speech.
     */
    private fun looksLikeAudienceCount(text: String, folded: String): Boolean {
        if (bareAudience.matches(folded)) return true
        if (timeAgo.matches(folded)) return true
        return text.any { it.isDigit() } && audienceWord.containsMatchIn(text)
    }

    /**
     * Rows of a downscaled frame that changed since the last poll, as a greyscale grid of
     * [width] x [height]. A playing video moves every frame; page furniture and titles do not.
     * Rows from [ignoreBelowRow] down are left out, because that is where the transcript card
     * redraws its own lines.
     */
    fun movingRows(
        previous: ByteArray,
        current: ByteArray,
        width: Int,
        height: Int,
        ignoreBelowRow: Int = height,
        threshold: Float = 0.02f,
    ): IntRange? {
        if (width <= 0 || height <= 0) return null
        if (previous.size < width * height || current.size < width * height) return null
        val needed = maxOf(1, (width * threshold).toInt())
        val lastRow = height.coerceAtMost(ignoreBelowRow)
        var first = -1
        var last = -1
        for (row in 0 until lastRow) {
            val base = row * width
            var changed = 0
            for (col in 0 until width) {
                val now = current[base + col].toInt() and 0xFF
                val before = previous[base + col].toInt() and 0xFF
                if (kotlin.math.abs(now - before) > 24) changed++
            }
            if (changed >= needed) {
                if (first < 0) first = row
                last = row
            }
        }
        return if (first < 0) null else first..last
    }

    /**
     * The smallest range holding every one of [rows]; null when nothing moved. Captions come and
     * go, so the strip is chosen from what moved over the last few polls, not just this one.
     */
    fun span(rows: List<IntRange>): IntRange? =
        rows.reduceOrNull { a, b -> minOf(a.first, b.first)..maxOf(a.last, b.last) }

    /**
     * The subtitle strip at the bottom of the box that moved, in frame pixels. [moving] indexes a
     * [gridHeight]-row sample of the frame, so the strip follows a portrait player's video (top
     * third of the screen) as well as a fullscreen one. A card parked on the strip pushes it up;
     * a card that covers it leaves nothing to read, and the caller falls back.
     */
    fun videoSubtitleBand(
        moving: IntRange?,
        gridHeight: Int,
        frameHeight: Int,
        cardTop: Int,
        cardBottom: Int,
    ): IntRange? {
        if (moving == null || gridHeight <= 0 || frameHeight <= 1) return null
        val videoTop = (moving.first.toFloat() / gridHeight * frameHeight).toInt().coerceIn(0, frameHeight - 1)
        val videoBottom = ((moving.last + 1).toFloat() / gridHeight * frameHeight).toInt()
            .coerceIn(videoTop + 1, frameHeight)
        // A clock or a spinner changing a few rows is not a video.
        if (videoBottom - videoTop < frameHeight * 0.12f) return null
        val strip = maxOf((videoBottom - videoTop) * 0.22f, frameHeight * 0.06f).toInt()
        val top = maxOf(videoTop, videoBottom - strip)
        val card = cardTop.coerceAtLeast(0)
        if (card <= top && cardBottom >= videoBottom) return null
        val end = if (card in (top + 1) until videoBottom) card else videoBottom
        val start = maxOf(videoTop, end - strip)
        if (end - start < 2) return null
        return start..end
    }

    private fun endsSentence(text: String): Boolean = text.lastOrNull()?.let { it in terminal } == true

    /** "SKIP AD" or "BASE44" is a label; shouting subtitles keep their punctuation. Only a cased
     * script can shout, so Arabic and other caseless lines always pass here. */
    private fun isShouting(text: String): Boolean {
        if (text.none { it in 'a'..'z' || it in 'A'..'Z' }) return false
        val letters = text.filter { it.isLetter() }
        if (letters.length < 4) return false
        if (letters.any { it.isLowerCase() }) return false
        if (text.split(' ').count { it.any { ch -> ch.isLetter() } } > 3) return false
        return !endsSentence(text)
    }

    /** "DDR5 16GB RAM", "RTX 4090", "RAM": most of the line is a part number. */
    private fun isSpecSheet(text: String): Boolean {
        val tokens = text.split(Regex("\\s+"))
            .map { it.trim { ch -> !ch.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        if (tokens.size == 1) {
            return specToken.matches(tokens.first()) || tokens.first().all { it.isDigit() }
        }
        val digits = tokens.count { token -> token.any { it.isDigit() } }
        if (digits == 0) return false
        val iffy = tokens.count { token ->
            token.any { it.isDigit() } || token.length <= 3 || specToken.matches(token)
        }
        return iffy == tokens.size && digits * 2 >= tokens.size
    }

    /**
     * A price tag ("$49.99", "50% off") is a handful of figures, while spoken lines that mention a
     * number ("I saved 50% today") are mostly words and must survive.
     */
    private fun isPriceLine(text: String): Boolean {
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.size > 4) return false
        val figures = tokens.count { token -> token.any { it.isDigit() } }
        return figures * 2 >= tokens.size
    }

    /** A caption is a phrase, or one word that ends a sentence; a lone "RAM" is neither. */
    private fun looksLikeSentence(text: String): Boolean {
        val words = text.split(Regex("\\s+")).filter { word -> word.any { it.isLetter() } }
        if (words.size >= 2) return true
        val only = words.firstOrNull() ?: return false
        if (endsSentence(only)) return true
        val letters = only.count { it.isLetter() }
        // A lone Latin token is a label ("RAM", "DDR5"); a lone Arabic word is speech ("نعم").
        // Four letters keeps short spoken answers ("Okay", "Yeah") and the label list above
        // covers the button words that short.
        if (only.none { it in 'a'..'z' || it in 'A'..'Z' }) return letters >= 2
        return letters >= 4
    }
}
