package com.khaleejilens.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.khaleejilens.MainActivity
import com.khaleejilens.R
import com.khaleejilens.data.provider.ProviderException
import com.khaleejilens.data.repository.TranslationRepository
import com.khaleejilens.data.settings.AppSettings
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.domain.engine.CaptionFilter
import com.khaleejilens.domain.engine.CaptionSpan
import com.khaleejilens.domain.engine.QuickDirection
import com.khaleejilens.domain.engine.TextDiff
import com.khaleejilens.domain.engine.TranscriptBuffer
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.domain.model.Language
import com.khaleejilens.domain.model.Languages
import com.khaleejilens.domain.model.SourceLanguage
import com.khaleejilens.ocr.OcrEngine
import com.khaleejilens.util.Permissions
import com.khaleejilens.util.Speech
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.min

@AndroidEntryPoint
class OverlayService : Service() {

    @Inject lateinit var settingsRepo: SettingsRepository
    @Inject lateinit var translations: TranslationRepository
    @Inject lateinit var ocr: OcrEngine

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var wm: WindowManager
    private lateinit var design: OverlayDesign
    private var bubble: BubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelContainer: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var cardContainer: LinearLayout? = null
    private var cardParams: WindowManager.LayoutParams? = null
    private var regionView: RegionSelectorView? = null
    private var regionParams: WindowManager.LayoutParams? = null
    private var settings: AppSettings = AppSettings()
    private var settingsLoaded = false
    private var bubbleSetting: Boolean? = null
    private var translatorContainer: LinearLayout? = null
    private var translatorBody: LinearLayout? = null
    private var translatorInput: EditText? = null
    private var pickerHost: LinearLayout? = null
    private var sourceChipValue: TextView? = null
    private var targetChipValue: TextView? = null
    private var quickDirection = QuickDirection()
    private var lastPairs: List<Pair<String, String>> = emptyList()
    private var busy = false
    private var screenWidth = 0
    private var screenHeight = 0

    private val transcript = TranscriptBuffer()
    private var transcriptJob: Job? = null
    private var transcriptContainer: LinearLayout? = null
    private var transcriptParams: WindowManager.LayoutParams? = null
    private var transcriptList: LinearLayout? = null
    private var transcriptScroll: ScrollView? = null
    private var transcriptStatus: TextView? = null
    private var transcriptScope: TextView? = null
    private var transcriptWholeScreen = false
    private var transcriptBusy = false
    private var transcriptRetryAt = 0L
    private var lastGrid: ByteArray? = null
    private var lastVideoBand: IntRange? = null
    private val recentMoves = ArrayDeque<IntRange>()
    private var transcriptPosX = -1
    private var transcriptPosY = -1
    private var transcriptWidth = -1
    private var transcriptHeight = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        design = OverlayDesign(this)
        val metrics = DisplayMetrics().also {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(it)
        }
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        startForegroundSafely()
        OverlayState.setRunning(true)

        scope.launch {
            settingsRepo.settings.collectLatest { updated ->
                settings = updated
                val first = !settingsLoaded
                settingsLoaded = true
                val bubbleChanged = bubbleSetting != updated.bubbleEnabled
                bubbleSetting = updated.bubbleEnabled
                if (!first && bubbleChanged) applyBubbleSetting(updated.bubbleEnabled)
            }
        }
        scope.launch {
            OverlayCommands.flow.collectLatest { command ->
                when (command) {
                    OverlayCommand.FullScreen -> captureAndTranslate(null)
                    OverlayCommand.SelectRegion -> showRegionSelector()
                }
            }
        }
        scope.launch {
            ScreenFrames.errors.collectLatest { message -> showCard(title = "Screen access", pairs = emptyList(), note = message) }
        }
        if (Permissions.canDrawOverlays(this)) {
            showBubble()
        } else {
            toastViaCard("Overlay permission is off. Open KhaleejiLens to grant it.")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW_BUBBLE -> {
                if (Permissions.canDrawOverlays(this)) showBubble() else toastViaCard("Overlay permission is off.")
            }
            ACTION_TURN_OFF_BUBBLE -> turnOffBubble()
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    private fun applyBubbleSetting(enabled: Boolean) {
        if (enabled) {
            if (Permissions.canDrawOverlays(this)) showBubble()
            return
        }
        hidePanel()
        hideBubble()
        if (transcriptJob?.isActive == true) {
            updateTranscriptStatus(getString(R.string.transcript_bubble_off))
        } else {
            stopSelf()
        }
    }

    private fun turnOffBubble() {
        stopTranscript()
        hidePanel()
        hideBubble()
        scope.launch {
            settingsRepo.setBubble(false)
            stopSelf()
        }
    }

    override fun onDestroy() {
        OverlayState.setRunning(false)
        transcriptJob?.cancel()
        hideBubble()
        hidePanel()
        hideCard()
        hideTranscript()
        hideTranslator()
        hideRegionSelector()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- bubble

    private fun showBubble() {
        if (bubble != null) return
        val size = design.dp(60f)
        val view = BubbleView(this, design)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - size - design.dp(10f)
            y = (screenHeight * 0.32f).toInt()
        }
        view.setOnTouchListener(DragTouchListener(params) { moved ->
            if (!moved) togglePanel()
        })
        wm.addView(view, params)
        bubble = view
        bubbleParams = params
    }

    private fun hideBubble() {
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        bubbleParams = null
    }

    private inner class DragTouchListener(
        private val params: WindowManager.LayoutParams,
        private val onTap: (moved: Boolean) -> Unit,
    ) : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        private var moved = false

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > design.dp(4f) || abs(dy) > design.dp(4f)) moved = true
                    if (moved) {
                        params.x = (startX + dx).coerceIn(0, screenWidth - v.width)
                        params.y = (startY + dy).coerceIn(0, screenHeight - v.height)
                        runCatching { wm.updateViewLayout(v, params) }
                        if (panelContainer != null) positionPanel()
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        onTap(false)
                    } else {
                        val size = v.width
                        val targetX = if (params.x + size / 2 < screenWidth / 2) design.dp(8f) else screenWidth - size - design.dp(8f)
                        params.x = targetX
                        runCatching { wm.updateViewLayout(v, params) }
                        positionPanel()
                    }
                    return true
                }
            }
            return false
        }
    }

    // ---------------------------------------------------------------- panel

    private fun togglePanel() {
        if (panelContainer != null) {
            hidePanel()
        } else {
            showPanel()
        }
    }

    private fun showPanel() {
        hidePanel()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(20f, design.background, design.border)
            setPadding(design.dp(8f), design.dp(12f), design.dp(8f), design.dp(8f))
            elevation = design.dp(10f).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(design.dp(14f), 0, design.dp(8f), design.dp(6f))
        }
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleColumn.addView(design.textView("KhaleejiLens", 15f, design.text, bold = true))
        titleColumn.addView(design.textView(getString(R.string.overlay_panel_subtitle), 11f, design.muted))
        header.addView(titleColumn)
        header.addView(
            design.textView("✕", 15f, design.muted).apply {
                gravity = Gravity.CENTER
                setPadding(design.dp(10f), design.dp(8f), design.dp(10f), design.dp(8f))
                setOnClickListener { hidePanel() }
            },
        )
        panel.addView(header)

        val pair = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = design.card(14f, design.surfaceAlt, 0)
            setPadding(design.dp(14f), design.dp(10f), design.dp(14f), design.dp(10f))
            isClickable = true
            setOnClickListener {
                hidePanel()
                openApp()
            }
        }
        pair.addView(
            design.textView(
                getString(R.string.overlay_pair, settings.sourceLanguage.flag + " " + settings.sourceLanguage.label, settings.targetFlag + " " + settings.targetLabel),
                12.5f,
                design.text,
                bold = true,
            ),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        pair.addView(design.textView("›", 18f, design.muted))
        panel.addView(
            pair,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(design.dp(8f), design.dp(6f), design.dp(8f), design.dp(4f))
            },
        )

        fun tileRow(
            leftGlyph: LensGlyph,
            leftLabel: Int,
            leftAction: () -> Unit,
            rightGlyph: LensGlyph? = null,
            rightLabel: Int = 0,
            rightAction: () -> Unit = {},
        ) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(
                design.iconTile(leftGlyph, getString(leftLabel)) {
                    hidePanel()
                    leftAction()
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
            )
            if (rightGlyph != null) {
                row.addView(
                    design.iconTile(rightGlyph, getString(rightLabel)) {
                        hidePanel()
                        rightAction()
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
                )
            }
            panel.addView(row)
        }

        tileRow(
            LensGlyph.SCREEN,
            R.string.overlay_tile_screen,
            { if (ScreenFrames.running.value) captureAndTranslate(null) else requestCapture(OverlayCommand.FullScreen) },
            LensGlyph.REGION,
            R.string.overlay_tile_region,
            { if (ScreenFrames.running.value) showRegionSelector() else requestCapture(OverlayCommand.SelectRegion) },
        )
        tileRow(
            LensGlyph.TRANSLATE,
            R.string.overlay_tile_translate,
            { showTranslator() },
            LensGlyph.COPY,
            R.string.overlay_tile_copy,
            { copyLastResult() },
        )
        tileRow(
            LensGlyph.OPEN,
            R.string.overlay_tile_open,
            { openApp() },
            null,
            0,
            {},
        )

        panel.addView(design.divider())
        panel.addView(
            design.actionRow(getString(R.string.overlay_turn_off), getString(R.string.overlay_turn_off_note)) {
                turnOffBubble()
            },
        )

        val width = min(design.dp(320f), screenWidth - design.dp(20f))
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        panelContainer = panel
        panelParams = params
        wm.addView(panel, params)
        positionPanel()
        panel.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                hidePanel()
                true
            } else false
        }
    }

    private fun copyLastResult() {
        val text = lastPairs.joinToString("\n") { it.second }
        if (text.isBlank()) {
            toastViaCard(getString(R.string.overlay_copy_empty))
            return
        }
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        toastViaCard(resources.getQuantityString(R.plurals.overlay_copied, lastPairs.size, lastPairs.size))
    }

    private fun openApp() {
        startActivity(
            Intent(this@OverlayService, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        )
    }

    private fun positionPanel() {
        val panel = panelContainer ?: return
        val params = panelParams ?: return
        val bubbleView = bubble ?: return
        val bubbleP = bubbleParams ?: return
        val width = params.width
        val estimatedHeight = design.dp(470f)
        params.x = (bubbleP.x + bubbleView.width / 2 - width / 2).coerceIn(design.dp(8f), screenWidth - width - design.dp(8f))
        val below = bubbleP.y + bubbleView.height + design.dp(10f)
        val above = bubbleP.y - estimatedHeight - design.dp(10f)
        params.y = when {
            below + estimatedHeight <= screenHeight - design.dp(8f) -> below
            above >= design.dp(8f) -> above
            else -> design.dp(8f)
        }
        runCatching { wm.updateViewLayout(panel, params) }
    }

    private fun hidePanel() {
        panelContainer?.let { runCatching { wm.removeView(it) } }
        panelContainer = null
        panelParams = null
    }

    // ---------------------------------------------------------------- transcript

    private fun startTranscript() {
        if (transcriptJob?.isActive == true) return
        hideCard()
        transcript.clear()
        transcriptRetryAt = 0L
        lastGrid = null
        lastVideoBand = null
        recentMoves.clear()
        buildTranscriptCard()
        transcriptJob = scope.launch {
            while (isActive) {
                delay(TRANSCRIPT_INTERVAL_MS)
                if (transcriptBusy) continue
                if (!ScreenFrames.running.value) {
                    updateTranscriptStatus(getString(R.string.transcript_waiting))
                    continue
                }
                val frame = ScreenFrames.latest(6_000) ?: continue
                val full = runCatching { frame.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: continue
                val region = cropForReading(full)
                if (region == null) {
                    full.recycle()
                    continue
                }
                val regionWidth = region.width
                val regionHeight = region.height
                val page = try {
                    ocr.recognize(region)
                } catch (_: Exception) {
                    null
                } finally {
                    if (region !== full) region.recycle()
                    full.recycle()
                }
                val lines = page?.lines.orEmpty()
                val pruned = transcript.hold(lines.map { it.text })
                val picked = CaptionFilter.select(
                    lines.map { CaptionSpan(it.text, it.box.top, it.box.bottom, it.box.left, it.box.right) },
                    regionWidth,
                    regionHeight,
                    transcriptWholeScreen,
                )
                val added = transcript.accept(picked)
                // A line whose translation failed last time is tried again on the next poll, so a
                // single dropped answer does not leave a caption sitting in the source language.
                val pending = transcript.snapshot()
                    .filter { it.translation == null && it.attempts < 2 }
                    .takeLast(6)
                if (pending.isEmpty() || SystemClock.elapsedRealtime() < transcriptRetryAt) {
                    if (added.isNotEmpty() || pruned.isNotEmpty()) renderTranscript()
                    continue
                }
                renderTranscript()
                transcriptBusy = true
                try {
                    val key = settingsRepo.readKey()
                    if (key.isBlank()) {
                        updateTranscriptStatus(getString(R.string.transcript_need_key))
                        break
                    }
                    val result = translations.translateLines(
                        pending.map { it.source },
                        settings.targetKey,
                        settings.providerConfig(key),
                    )
                    if (result.isEmpty() && added.isNotEmpty()) {
                        updateTranscriptStatus(getString(R.string.transcript_provider_error))
                    }
                    transcript.complete(pending, result)
                } catch (e: Exception) {
                    updateTranscriptStatus(e.message ?: getString(R.string.transcript_provider_error))
                    transcriptRetryAt = SystemClock.elapsedRealtime() + RETRY_BACKOFF_MS
                } finally {
                    transcriptBusy = false
                    renderTranscript()
                }
            }
        }
    }

    private fun cropForReading(full: Bitmap): Bitmap? {
        val cardTop = transcriptParams?.y ?: 0
        val cardBottom = cardTop + (transcriptContainer?.height ?: 0) + design.dp(8f)
        if (transcriptWholeScreen) {
            return crop(full, CaptionFilter.readingBand(full.height, cardBottom, true))
        }
        val hadPrevious = lastGrid != null
        val video = videoCrop(full, cardBottom)
        if (video != null) return video
        // Nothing to compare against yet: read on the next poll instead of guessing at the page.
        if (!hadPrevious) return null
        return crop(full, CaptionFilter.readingBand(full.height, cardBottom, false))
    }

    private fun crop(full: Bitmap, band: IntRange): Bitmap {
        val top = band.first
        val height = band.last - top
        return runCatching { Bitmap.createBitmap(full, 0, top, full.width, height) }.getOrElse { full }
    }

    /**
     * The bottom strip of the box that changed since the previous poll, in this frame's pixels.
     * A portrait player keeps its video in the top third of the screen and its caption above the
     * title, so the fixed bottom band read the description's view count instead of the caption.
     */
    private fun videoCrop(full: Bitmap, cardBottom: Int): Bitmap? {
        val grid = sampleGrid(full) ?: return null
        val previous = lastGrid
        lastGrid = grid
        if (previous == null || previous.size != grid.size) return null
        val cardRow = (cardBottom.toFloat() / full.height * GRID_ROWS).toInt().coerceIn(0, GRID_ROWS)
        val moving = CaptionFilter.movingRows(previous, grid, GRID_COLS, GRID_ROWS, cardRow)
        if (moving != null) {
            recentMoves.addLast(moving)
            while (recentMoves.size > MOTION_WINDOW) recentMoves.removeFirst()
        }
        val span = CaptionFilter.span(recentMoves)
        if (span == null) {
            // A still frame (a slide, a paused video) keeps the last caption strip rather than
            // dropping back to the bottom of the page, which holds the view count and comments.
            val kept = lastVideoBand ?: return null
            return crop(full, kept)
        }
        val cardTop = transcriptParams?.y ?: 0
        val band = CaptionFilter.videoSubtitleBand(span, GRID_ROWS, full.height, cardTop, cardBottom)
            ?: return null
        lastVideoBand = band
        return crop(full, band)
    }

    /** 64x128 greyscale sample of the frame; enough rows to find a video, cheap enough per poll. */
    private fun sampleGrid(full: Bitmap): ByteArray? = runCatching {
        val small = Bitmap.createScaledBitmap(full, GRID_COLS, GRID_ROWS, false)
        val pixels = IntArray(GRID_COLS * GRID_ROWS)
        small.getPixels(pixels, 0, GRID_COLS, 0, 0, GRID_COLS, GRID_ROWS)
        if (small !== full) small.recycle()
        ByteArray(pixels.size) { i ->
            val pixel = pixels[i]
            val luma = ((pixel shr 16 and 0xFF) * 0.299 +
                (pixel shr 8 and 0xFF) * 0.587 +
                (pixel and 0xFF) * 0.114).toInt()
            luma.toByte()
        }
    }.getOrNull()

    private fun stopTranscript() {
        transcriptJob?.cancel()
        transcriptJob = null
        transcriptBusy = false
        hideTranscript()
    }

    private fun buildTranscriptCard() {
        hideTranscript()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(20f, design.background, design.border)
            elevation = design.dp(10f).toFloat()
        }
        val handle = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, design.dp(9f), 0, design.dp(3f))
        }
        handle.addView(
            View(this).apply { background = design.pill(design.alpha(design.muted, 0.7f)) },
            LinearLayout.LayoutParams(design.dp(44f), design.dp(4f)),
        )
        card.addView(handle)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(design.dp(14f), design.dp(4f), design.dp(10f), design.dp(8f))
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titles.addView(design.textView(getString(R.string.transcript_title), 15f, design.text, bold = true))
        val status = design.textView(getString(R.string.transcript_starting), 11f, design.muted).apply { maxLines = 2 }
        titles.addView(status)
        header.addView(titles)
        header.addView(
            design.textView("✕", 15f, design.muted).apply {
                gravity = Gravity.CENTER
                setPadding(design.dp(12f), design.dp(10f), design.dp(12f), design.dp(10f))
                setOnClickListener { stopTranscript() }
            },
        )
        card.addView(header)
        card.addView(design.divider())

        val scroll = ScrollView(this).apply { isFillViewport = false }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(design.dp(14f), design.dp(10f), design.dp(14f), design.dp(10f))
        }
        scroll.addView(list)
        card.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(design.dp(10f), design.dp(8f), design.dp(10f), design.dp(2f))
        }
        buttons.addView(
            design.ghostButton(getString(R.string.transcript_copy)) { copyTranscript() },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = design.dp(6f) },
        )
        buttons.addView(
            design.ghostButton(getString(R.string.transcript_clear)) {
                transcript.clear()
                renderTranscript()
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        card.addView(buttons)

        val scopeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(design.dp(14f), design.dp(2f), design.dp(14f), design.dp(10f))
        }
        val scope = design.textView(scopeLabel(), 11f, design.accent, bold = true).apply {
            setPadding(0, design.dp(8f), 0, design.dp(8f))
            setOnClickListener {
                transcriptWholeScreen = !transcriptWholeScreen
                lastGrid = null
                recentMoves.clear()
                text = scopeLabel()
            }
        }
        scopeRow.addView(scope, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        card.addView(scopeRow)

        val gripRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, 0, design.dp(8f), design.dp(6f))
        }
        val grip = ResizeGripView(this, design)
        gripRow.addView(grip, LinearLayout.LayoutParams(design.dp(44f), design.dp(44f)))
        card.addView(gripRow)

        transcriptContainer = card
        transcriptList = list
        transcriptScroll = scroll
        transcriptStatus = status
        transcriptScope = scope

        val minCardWidth = design.dp(200f)
        val minCardHeight = design.dp(200f)
        val maxCardHeight = (screenHeight * 0.85f).toInt()
        val cardWidth = if (transcriptWidth > 0) {
            transcriptWidth.coerceIn(minCardWidth, screenWidth)
        } else {
            screenWidth - design.dp(16f)
        }
        val cardHeight = if (transcriptHeight > 0) {
            transcriptHeight.coerceIn(minCardHeight, maxCardHeight)
        } else {
            min((screenHeight * 0.46f).toInt(), design.dp(360f))
        }
        val params = WindowManager.LayoutParams(
            cardWidth,
            cardHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = if (transcriptPosX >= 0) {
                transcriptPosX.coerceIn(0, (screenWidth - cardWidth).coerceAtLeast(0))
            } else {
                ((screenWidth - cardWidth) / 2).coerceAtLeast(0)
            }
            y = if (transcriptPosY >= 0) {
                transcriptPosY.coerceIn(0, (screenHeight - cardHeight).coerceAtLeast(0))
            } else {
                design.dp(56f)
            }
        }
        transcriptParams = params

        var grabX = 0
        var grabY = 0
        var lastTapTime = 0L
        var lastTapX = 0f
        var lastTapY = 0f
        val tapSlop = design.dp(28f).toFloat()
        val drag = View.OnTouchListener { _, event ->
            val current = transcriptParams
            val container = transcriptContainer
            if (current == null || container == null) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val doubleTap = event.eventTime - lastTapTime <= 300 &&
                        abs(event.rawX - lastTapX) <= tapSlop &&
                        abs(event.rawY - lastTapY) <= tapSlop
                    lastTapTime = if (doubleTap) 0L else event.eventTime
                    lastTapX = event.rawX
                    lastTapY = event.rawY
                    if (doubleTap) {
                        resetTranscriptSize()
                        return@OnTouchListener true
                    }
                    grabX = current.x - event.rawX.toInt()
                    grabY = current.y - event.rawY.toInt()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxX = (screenWidth - container.width).coerceAtLeast(0)
                    val maxY = (screenHeight - container.height).coerceAtLeast(0)
                    current.x = (event.rawX.toInt() + grabX).coerceIn(0, maxX)
                    current.y = (event.rawY.toInt() + grabY).coerceIn(0, maxY)
                    transcriptPosX = current.x
                    transcriptPosY = current.y
                    runCatching { wm.updateViewLayout(container, current) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        handle.setOnTouchListener(drag)
        titles.setOnTouchListener(drag)

        var sizeX = 0f
        var sizeY = 0f
        var sizeW = 0
        var sizeH = 0
        val resize = View.OnTouchListener { _, event ->
            val current = transcriptParams
            val container = transcriptContainer
            if (current == null || container == null) return@OnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    sizeX = event.rawX
                    sizeY = event.rawY
                    sizeW = current.width
                    sizeH = current.height
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxWidth = (screenWidth - current.x).coerceAtLeast(minCardWidth)
                    val maxHeight = (screenHeight - current.y).coerceAtLeast(minCardHeight)
                    current.width = (sizeW + (event.rawX - sizeX).toInt()).coerceIn(minCardWidth, maxWidth)
                    current.height = (sizeH + (event.rawY - sizeY).toInt()).coerceIn(minCardHeight, maxHeight)
                    transcriptWidth = current.width
                    transcriptHeight = current.height
                    runCatching { wm.updateViewLayout(container, current) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        grip.setOnTouchListener(resize)

        wm.addView(card, params)
        renderTranscript()
    }

    private fun resetTranscriptSize() {
        val container = transcriptContainer ?: return
        val current = transcriptParams ?: return
        val width = (screenWidth - design.dp(16f)).coerceAtLeast(design.dp(200f))
        val height = min((screenHeight * 0.46f).toInt(), design.dp(360f))
        transcriptWidth = -1
        transcriptHeight = -1
        current.width = width
        current.height = height
        current.x = ((screenWidth - width) / 2).coerceAtLeast(0)
        current.y = current.y.coerceIn(0, (screenHeight - height).coerceAtLeast(0))
        transcriptPosX = current.x
        transcriptPosY = current.y
        runCatching { wm.updateViewLayout(container, current) }
    }

    private fun scopeLabel(): String = getString(
        if (transcriptWholeScreen) R.string.transcript_scope_whole else R.string.transcript_scope_subs,
    )

    private fun renderTranscript() {
        val list = transcriptList ?: return
        list.removeAllViews()
        val lines = transcript.snapshot()
        if (lines.isEmpty()) {
            list.addView(design.textView(getString(R.string.transcript_empty), 12.5f, design.muted))
            transcriptStatus?.text = getString(R.string.transcript_reading)
            return
        }
        lines.forEachIndexed { index, line ->
            val source = design.textView(line.source, 12f, design.muted)
            source.maxLines = 3
            list.addView(source)
            val translation = line.translation
            if (translation == null) {
                list.addView(
                    design.textView(getString(R.string.transcript_pending), 12f, design.muted).apply {
                        setPadding(0, design.dp(3f), 0, design.dp(9f))
                    },
                )
            } else {
                val translated = if (settings.targetIsArabic) {
                    design.arabicView(translation, 15.5f, design.accentDeep)
                } else {
                    design.textView(translation, 15.5f, design.accentDeep)
                }
                translated.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
                translated.setPadding(0, design.dp(3f), 0, design.dp(9f))
                list.addView(translated)
            }
            if (index != lines.lastIndex) list.addView(design.divider())
        }
        transcriptStatus?.text = resources.getQuantityString(
            R.plurals.transcript_lines,
            lines.size,
            lines.size,
            settings.targetLabel,
        )
        transcriptScroll?.post { transcriptScroll?.fullScroll(View.FOCUS_DOWN) }
    }

    private fun updateTranscriptStatus(message: String) {
        transcriptStatus?.text = message
    }

    private fun copyTranscript() {
        if (transcript.size == 0) {
            toastViaCard(getString(R.string.transcript_empty))
            return
        }
        val text = transcript.snapshot().joinToString("\n") { line ->
            line.translation?.let { getString(R.string.transcript_line_pair, line.source, it) } ?: line.source
        }
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
        toastViaCard(resources.getQuantityString(R.plurals.transcript_copied, transcript.size, transcript.size))
    }

    private fun hideTranscript() {
        transcriptContainer?.let { runCatching { wm.removeView(it) } }
        transcriptContainer = null
        transcriptParams = null
        transcriptList = null
        transcriptScroll = null
        transcriptStatus = null
        transcriptScope = null
    }

    // ---------------------------------------------------------------- capture

    private fun requestCapture(command: OverlayCommand) {
        ScreenCaptureController.pending = command
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_CAPTURE_REQUEST, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(intent)
    }

    private fun captureAndTranslate(region: RectF?) {
        if (!ScreenFrames.running.value) {
            requestCapture(OverlayCommand.FullScreen)
            return
        }
        val bitmap = ScreenFrames.latest() ?: run {
            showCard("Screen", emptyList(), "No frame yet. Give it a second and try again.")
            return
        }
        val copy = try {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (_: Exception) {
            null
        } ?: return
        val cropped = if (region != null) {
            val left = region.left.toInt().coerceIn(0, copy.width - 8)
            val top = region.top.toInt().coerceIn(0, copy.height - 8)
            val right = region.right.toInt().coerceIn(left + 8, copy.width)
            val bottom = region.bottom.toInt().coerceIn(top + 8, copy.height)
            try {
                Bitmap.createBitmap(copy, left, top, right - left, bottom - top).also { if (it !== copy) copy.recycle() }
            } catch (_: Exception) {
                copy
            }
        } else copy
        processBitmap(cropped)
    }

    private fun processBitmap(bitmap: Bitmap) {
        if (busy) {
            if (bitmap !== ScreenFrames.latest()) bitmap.recycle()
            return
        }
        busy = true
        bubble?.working = true
        scope.launch {
            try {
                val page = ocr.recognize(bitmap)
                val intoArabic = settings.targetIsArabic
                val targetKey = settings.targetKey
                val usable = page.lines
                    .map { it.text }
                    .filter { line -> line.count { it.isLetter() } >= 2 }
                    .filter { line -> !intoArabic || !com.khaleejilens.domain.engine.ScriptDetector.hasArabic(line) }
                    .distinct()
                    .take(28)
                if (usable.isEmpty()) {
                    showCard(
                        "Nothing to translate",
                        emptyList(),
                        if (intoArabic) {
                            "No non-Arabic text was found. If this screen is already in Arabic, pick another target."
                        } else {
                            "No text was found on this screen."
                        },
                        error = false,
                    )
                    return@launch
                }
                translateLines(usable, targetKey)
            } catch (e: Exception) {
                showCard("Screen translate", emptyList(), e.message ?: "Could not read this screen.")
            } finally {
                busy = false
                bubble?.working = false
                if (bitmap !== ScreenFrames.latest()) bitmap.recycle()
            }
        }
    }

    private suspend fun translateLines(lines: List<String>, targetKey: String) {
        val key = settingsRepo.readKey()
        if (key.isBlank()) {
            showCard(
                "Add a key first",
                emptyList(),
                "KhaleejiLens uses your own provider key. Open the app → Settings → Translation engine.",
            )
            return
        }
        val config = settings.providerConfig(key)
        try {
            val result = translations.translateLines(lines, targetKey, config)
            val pairs = lines.mapIndexedNotNull { index, line ->
                result[index + 1]?.let { line to it }
            }
            lastPairs = pairs
            if (pairs.isEmpty()) {
                showCard("Screen translate", emptyList(), "The model returned no usable lines for this screen.")
            } else {
                showCard("${settings.targetFlag} ${settings.targetLabel} · ${pairs.size} lines", pairs, null)
            }
        } catch (e: ProviderException) {
            showCard("Provider error", emptyList(), e.message ?: "The provider rejected the request.")
        }
    }

    // ---------------------------------------------------------------- quick translate

    private fun showTranslator() {
        hideTranslator()
        quickDirection = QuickDirection.of(
            settings.sourceLanguage,
            settings.targetLanguage,
            settings.targetDialect,
        )
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(20f)
            setPadding(design.dp(16f), design.dp(14f), design.dp(16f), design.dp(14f))
            elevation = design.dp(10f).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            design.textView(getString(R.string.overlay_translate_title), 17f, design.text, bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        header.addView(design.ghostButton("✕", design.muted) { hideTranslator() })
        container.addView(header)
        val direction = directionRow()
        container.addView(
            direction,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = design.dp(10f)
            },
        )

        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        container.addView(body)
        val picker = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        container.addView(picker)

        val input = EditText(this).apply {
            hint = getString(R.string.overlay_translate_hint)
            setHintTextColor(design.muted)
            setTextColor(design.text)
            textSize = 16f
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP or Gravity.START
            background = design.card(14f, design.surfaceAlt, design.border)
            setPadding(design.dp(12f), design.dp(10f), design.dp(12f), design.dp(10f))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        body.addView(
            input,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = design.dp(8f)
            },
        )

        val result = design.textView("", 16f, design.text).apply {
            setTextIsSelectable(true)
            visibility = View.GONE
        }
        body.addView(
            result,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = design.dp(10f)
            },
        )

        var translateAction: (() -> Unit)? = null
        val translate = design.primaryButton(getString(R.string.overlay_translate_action)) {
            translateAction?.invoke()
        }
        translateAction = {
            val raw = input.text.toString().trim()
            if (raw.isEmpty()) {
                result.visibility = View.VISIBLE
                result.text = getString(R.string.overlay_translate_empty)
            } else {
                result.visibility = View.VISIBLE
                result.text = getString(R.string.overlay_translate_working)
                translate.isEnabled = false
                scope.launch {
                    val key = settingsRepo.readKey()
                    if (key.isBlank()) {
                        result.text = getString(R.string.overlay_translate_no_key)
                        translate.isEnabled = true
                        return@launch
                    }
                    try {
                        val answer = translations.translateTextInline(
                            raw,
                            quickDirection.targetKey,
                            settings.providerConfig(key),
                            quickDirection.source,
                            settings.accuracy,
                        )
                        result.text = answer?.takeIf { it.isNotBlank() } ?: getString(R.string.overlay_translate_empty_answer)
                    } catch (e: Exception) {
                        result.text = e.message ?: getString(R.string.overlay_translate_failed)
                    } finally {
                        translate.isEnabled = true
                    }
                }
            }
        }

        val clear = design.ghostButton(getString(R.string.overlay_translate_clear), design.muted) {
            input.setText("")
            result.text = ""
            result.visibility = View.GONE
        }
        val copy = design.ghostButton(getString(R.string.overlay_translate_copy), design.accentDeep) {
            val text = result.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text))
            }
        }
        val speak = design.ghostButton(getString(R.string.overlay_translate_speak), design.accentDeep) {
            val text = result.text?.toString().orEmpty()
            if (text.isNotBlank()) {
                Speech.speak(this, text, quickDirection.language?.id ?: "ar")
            }
        }

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        buttons.addView(clear)
        buttons.addView(translate)
        buttons.addView(copy)
        buttons.addView(speak)
        body.addView(
            buttons,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = design.dp(10f)
            },
        )

        val width = minOf(screenWidth - design.dp(32f), design.dp(420f))
        val params = WindowManager.LayoutParams(
            width,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = design.dp(64f)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        wm.addView(container, params)
        translatorContainer = container
        translatorBody = body
        pickerHost = picker
        translatorInput = input
        input.requestFocus()
        input.post {
            getSystemService(InputMethodManager::class.java)
                ?.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideTranslator() {
        val container = translatorContainer ?: return
        translatorContainer = null
        translatorInput = null
        translatorBody = null
        pickerHost = null
        sourceChipValue = null
        targetChipValue = null
        runCatching { wm.removeView(container) }
    }

    // ---------------------------------------------------------------- direction

    /** From and to, with the swap in between: the pair is changed here, never in the app. */
    private fun directionRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val (fromChip, fromValue) = directionChip(getString(R.string.overlay_from)) {
            showDirectionPicker(forTarget = false)
        }
        sourceChipValue = fromValue
        val swap = design.textView("⇄", 17f, design.accentDeep, bold = true).apply {
            gravity = Gravity.CENTER
            background = design.card(999f, design.surfaceAlt, design.border)
            contentDescription = getString(R.string.overlay_swap)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                val typedIsArabic = com.khaleejilens.domain.engine.ScriptDetector.hasArabic(
                    translatorInput?.text?.toString().orEmpty(),
                )
                quickDirection = quickDirection.swapped(textIsArabic = typedIsArabic)
                applyDirection()
                saveDirection()
            }
        }
        val (toChip, toValue) = directionChip(getString(R.string.overlay_to)) {
            showDirectionPicker(forTarget = true)
        }
        targetChipValue = toValue

        row.addView(fromChip, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(
            swap,
            LinearLayout.LayoutParams(design.dp(44f), design.dp(44f)).apply {
                marginStart = design.dp(8f)
                marginEnd = design.dp(8f)
            },
        )
        row.addView(toChip, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        applyDirection()
        return row
    }

    private fun directionChip(caption: String, onClick: () -> Unit): Pair<LinearLayout, TextView> {
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(14f, design.surfaceAlt, design.border)
            setPadding(design.dp(11f), design.dp(7f), design.dp(11f), design.dp(7f))
            minimumHeight = design.dp(44f)
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        chip.addView(
            design.textView(caption.uppercase(Locale.getDefault()), 9f, design.muted, bold = true).apply {
                letterSpacing = 0.09f
            },
        )
        val value = design.textView("", 12.5f, design.text, bold = true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, design.dp(2f), 0, 0)
        }
        chip.addView(value)
        return chip to value
    }

    private fun applyDirection() {
        sourceChipValue?.text = "${quickDirection.source.flag} ${quickDirection.source.label}"
        targetChipValue?.text = "${quickDirection.targetFlag} ${quickDirection.targetLabel}"
    }

    private fun saveDirection() {
        scope.launch {
            settingsRepo.setDirection(quickDirection.source, quickDirection.language, quickDirection.dialect)
        }
    }

    /** The list of sources or targets, shown inside the card so the app is never opened. */
    private fun showDirectionPicker(forTarget: Boolean) {
        val host = pickerHost ?: return
        val body = translatorBody ?: return
        host.removeAllViews()
        body.visibility = View.GONE
        host.visibility = View.VISIBLE
        translatorInput?.clearFocus()
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(host.windowToken, 0)

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = getString(
            if (forTarget) R.string.overlay_pick_target_title else R.string.overlay_pick_source_title,
        )
        head.addView(
            design.textView(title, 14f, design.text, bold = true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        head.addView(design.ghostButton(getString(R.string.overlay_pick_done), design.muted) {
            closeDirectionPicker()
        })
        host.addView(head)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (!forTarget) {
            list.addView(
                pickerRow(
                    "🌐",
                    getString(R.string.overlay_source_auto),
                    null,
                    quickDirection.source.kind == SourceLanguage.Kind.AUTO,
                ) { chooseSource(SourceLanguage.AUTO) },
            )
            list.addView(
                pickerRow(
                    "🔤",
                    getString(R.string.overlay_source_arabizi),
                    null,
                    quickDirection.source.kind == SourceLanguage.Kind.ARABIZI,
                ) { chooseSource(SourceLanguage.ARABIZI) },
            )
        }

        list.addView(pickerCaption(getString(R.string.overlay_pick_dialects)))
        Dialect.entries.forEach { dialect ->
            val selected = if (forTarget) {
                quickDirection.language == null && quickDirection.dialect == dialect
            } else {
                quickDirection.source.id == SourceLanguage.of(dialect).id
            }
            list.addView(
                pickerRow(dialect.flag, dialect.labelEn, dialect.region.labelEn, selected) {
                    if (forTarget) chooseTarget(dialect) else chooseSource(SourceLanguage.of(dialect))
                },
            )
        }

        list.addView(pickerCaption(getString(R.string.overlay_pick_languages)))
        Languages.all.forEach { language ->
            val selected = if (forTarget) {
                quickDirection.language?.id == language.id
            } else {
                quickDirection.source.id == SourceLanguage.of(language).id
            }
            list.addView(
                pickerRow(language.flag, language.labelEn, language.native, selected) {
                    if (forTarget) chooseTarget(language) else chooseSource(SourceLanguage.of(language))
                },
            )
        }

        val sheetHeight = minOf(design.dp(300f), screenHeight - design.dp(250f))
            .coerceAtLeast(design.dp(160f))
        val scroll = ScrollView(this).apply {
            addView(list)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                sheetHeight,
            ).apply { topMargin = design.dp(6f) }
        }
        host.addView(scroll)
    }

    private fun closeDirectionPicker() {
        pickerHost?.removeAllViews()
        pickerHost?.visibility = View.GONE
        translatorBody?.visibility = View.VISIBLE
        translatorInput?.requestFocus()
    }

    private fun chooseSource(value: SourceLanguage) {
        quickDirection = quickDirection.from(value)
        afterDirectionPick()
    }

    private fun chooseTarget(value: Dialect) {
        quickDirection = quickDirection.toward(value)
        afterDirectionPick()
    }

    private fun chooseTarget(value: Language) {
        quickDirection = quickDirection.toward(value)
        afterDirectionPick()
    }

    private fun afterDirectionPick() {
        applyDirection()
        saveDirection()
        closeDirectionPicker()
    }

    private fun pickerCaption(value: String): TextView =
        design.textView(value.uppercase(Locale.getDefault()), 9f, design.muted, bold = true).apply {
            letterSpacing = 0.09f
            setPadding(design.dp(10f), design.dp(12f), 0, design.dp(2f))
        }

    private fun pickerRow(
        flag: String,
        title: String,
        subtitle: String?,
        selected: Boolean,
        onClick: () -> Unit,
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = design.dp(46f)
            setPadding(design.dp(10f), design.dp(7f), design.dp(10f), design.dp(7f))
            if (selected) background = design.card(12f, design.surfaceAlt, design.border)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        row.addView(
            design.textView(flag, 15f, design.text),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = design.dp(10f)
            },
        )
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        column.addView(design.textView(title, 13.5f, if (selected) design.accentDeep else design.text, bold = selected))
        subtitle?.takeIf { it.isNotBlank() && it != title }?.let {
            column.addView(
                design.textView(it, 10.5f, design.muted).apply { setPadding(0, design.dp(1f), 0, 0) },
            )
        }
        row.addView(column)
        if (selected) row.addView(design.textView("✓", 13f, design.accentDeep, bold = true))
        return row
    }

    // ---------------------------------------------------------------- region

    private fun showRegionSelector() {
        hideRegionSelector()
        val view = RegionSelectorView(this, design)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        val frame = android.widget.FrameLayout(this)
        frame.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val cancel = design.ghostButton("Cancel", color = design.text) {
            hideRegionSelector()
        }.apply {
            layoutParams = android.widget.FrameLayout.LayoutParams(
                design.dp(120f),
                design.dp(46f),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
            ).apply { bottomMargin = design.dp(40f) }
        }
        frame.addView(cancel)
        view.onSelected = { rect ->
            hideRegionSelector()
            captureAndTranslate(rect)
        }
        regionView = view
        regionParams = params
        wm.addView(frame, params)
        // Keep the frame reference for removal.
        regionHost = frame
    }

    private var regionHost: View? = null

    private fun hideRegionSelector() {
        regionHost?.let { runCatching { wm.removeView(it) } }
        regionHost = null
        regionView = null
        regionParams = null
    }

    // ---------------------------------------------------------------- card

    private fun showCard(title: String, pairs: List<Pair<String, String>>, note: String?, error: Boolean = true) {
        hideCard()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(20f, design.background, if (error) design.alpha(design.danger, 0.5f) else design.border)
            setPadding(design.dp(16f), design.dp(14f), design.dp(16f), design.dp(12f))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleView = design.textView(title, 13.5f, if (error) design.danger else design.accentDeep, bold = true)
        titleView.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        header.addView(titleView)
        val close = design.textView("✕", 14f, design.muted).apply {
            gravity = Gravity.CENTER
            setPadding(design.dp(8f), 0, design.dp(4f), 0)
            setOnClickListener { hideCard() }
        }
        header.addView(close)
        card.addView(header)

        note?.let {
            val noteView = design.textView(it, 12.5f, design.muted)
            noteView.setPadding(0, design.dp(6f), 0, 0)
            card.addView(noteView)
        }

        if (pairs.isNotEmpty()) {
            val scroll = ScrollView(this).apply {
                isFillViewport = false
            }
            val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            pairs.take(14).forEach { (source, translated) ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(0, design.dp(9f), 0, design.dp(9f))
                }
                val sourceView = design.textView(source, 11.5f, design.muted)
                sourceView.maxLines = 2
                sourceView.ellipsize = android.text.TextUtils.TruncateAt.END
                row.addView(sourceView)
                val translatedView = if (settings.targetIsArabic) {
                    design.arabicView(translated, settings.overlayTextSize.toFloat(), design.text)
                } else {
                    design.textView(translated, settings.overlayTextSize.toFloat(), design.text)
                }
                translatedView.textDirection = View.TEXT_DIRECTION_FIRST_STRONG
                row.addView(translatedView)
                column.addView(row)
                column.addView(design.divider())
            }
            scroll.addView(column)
            card.addView(
                scroll,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f),
            )
            val footer = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(0, design.dp(8f), 0, 0)
            }
            footer.addView(
                design.ghostButton("Copy all") {
                    val clipboard = getSystemService(android.content.ClipboardManager::class.java)
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                            "KhaleejiLens",
                            pairs.joinToString("\n") { it.second },
                        ),
                    )
                    showCard("Copied", emptyList(), "${pairs.size} translated lines on the clipboard.", error = false)
                }.apply { setPadding(design.dp(14f), design.dp(8f), design.dp(14f), design.dp(8f)) },
            )
            card.addView(footer)
        }

        val maxHeight = min((screenHeight * 0.46f).toInt(), design.dp(430f))
        val params = WindowManager.LayoutParams(
            screenWidth - design.dp(24f),
            maxHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = design.dp(16f)
        }
        cardContainer = card
        cardParams = params
        wm.addView(card, params)
    }

    private fun toastViaCard(message: String) {
        showCard("KhaleejiLens", emptyList(), message, error = false)
    }

    private fun hideCard() {
        cardContainer?.let { runCatching { wm.removeView(it) } }
        cardContainer = null
        cardParams = null
    }

    // ---------------------------------------------------------------- foreground

    private fun startForegroundSafely() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Floating lens", NotificationManager.IMPORTANCE_LOW).apply {
                description = "The KhaleejiLens bubble is available over other apps."
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            this,
            10,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            11,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile_lens)
            .setContentTitle("KhaleejiLens lens is on")
            .setContentText("Tap the bubble in any app to translate the screen.")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(open)
            .addAction(0, "Hide", stop)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL = "overlay_lens"
        private const val NOTIFICATION_ID = 4712

        /** Short captions can turn over in under 3 s, so the transcript polls faster than the lens. */
        private const val TRANSCRIPT_INTERVAL_MS = 1_700L

        /** After a failed call the app waits before retrying the same lines, instead of every poll. */
        private const val RETRY_BACKOFF_MS = 12_000L

        /** Sample grid the poll compares frame to frame to find the playing video. */
        private const val GRID_COLS = 64
        private const val GRID_ROWS = 128

        /** Polls whose motion is unioned, so a caption that blinks off does not move the strip. */
        private const val MOTION_WINDOW = 8
        const val ACTION_SHOW_BUBBLE = "com.khaleejilens.action.SHOW_BUBBLE"
        const val ACTION_TURN_OFF_BUBBLE = "com.khaleejilens.action.TURN_OFF_BUBBLE"
        const val ACTION_STOP = "com.khaleejilens.action.STOP_OVERLAY"

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
                .setAction(ACTION_SHOW_BUBBLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_STOP))
        }

        /** Clears the switch state and removes the bubble everywhere it is showing. */
        fun turnOff(context: Context) {
            if (!OverlayState.running.value) return
            context.startService(
                Intent(context, OverlayService::class.java).setAction(ACTION_TURN_OFF_BUBBLE),
            )
        }
    }
}

object OverlayState {
    private val _running = kotlinx.coroutines.flow.MutableStateFlow(false)
    val running: kotlinx.coroutines.flow.StateFlow<Boolean> = _running.asStateFlow()

    fun setRunning(value: Boolean) {
        _running.value = value
    }
}

sealed interface OverlayCommand {
    data object FullScreen : OverlayCommand
    data object SelectRegion : OverlayCommand
}

object OverlayCommands {
    private val _flow = kotlinx.coroutines.flow.MutableSharedFlow<OverlayCommand>(extraBufferCapacity = 4)
    val flow: kotlinx.coroutines.flow.SharedFlow<OverlayCommand> = _flow
    fun send(command: OverlayCommand) {
        _flow.tryEmit(command)
    }
}
