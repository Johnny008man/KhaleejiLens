package com.khaleejilens.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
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
import com.khaleejilens.domain.engine.TextDiff
import com.khaleejilens.domain.model.Dialect
import com.khaleejilens.ocr.OcrEngine
import com.khaleejilens.util.Permissions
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
    private var autoJob: Job? = null
    private var lastScreenText = ""
    private var lastTranslatedText = ""
    private var busy = false
    private var screenWidth = 0
    private var screenHeight = 0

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
            settingsRepo.settings.collectLatest { updated -> settings = updated }
        }
        scope.launch {
            OverlayCommands.flow.collectLatest { command ->
                when (command) {
                    OverlayCommand.FullScreen -> captureAndTranslate(null)
                    OverlayCommand.SelectRegion -> showRegionSelector()
                    OverlayCommand.ToggleAuto -> toggleAuto()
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
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        OverlayState.setRunning(false)
        autoJob?.cancel()
        hideBubble()
        hidePanel()
        hideCard()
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
            setPadding(design.dp(6f), design.dp(12f), design.dp(6f), design.dp(10f))
            elevation = design.dp(10f).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(design.dp(16f), 0, design.dp(10f), design.dp(8f))
        }
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleColumn.addView(design.textView("KhaleejiLens", 15f, design.text, bold = true))
        titleColumn.addView(
            design.textView(
                "${settings.targetFlag} ${settings.targetLabel} · screen lens",
                11f,
                design.muted,
            ),
        )
        header.addView(titleColumn)
        val close = design.textView("✕", 15f, design.muted).apply {
            gravity = Gravity.CENTER
            setPadding(design.dp(10f), design.dp(8f), design.dp(10f), design.dp(8f))
            setOnClickListener { hidePanel() }
        }
        header.addView(close)
        panel.addView(header)
        panel.addView(design.divider())

        panel.addView(
            design.actionRow("Whole screen", "Read this screen and show the translation") {
                hidePanel()
                if (ScreenFrames.running.value) captureAndTranslate(null) else requestCapture(OverlayCommand.FullScreen)
            },
        )
        panel.addView(
            design.actionRow("Choose an area", "Drag a box over a chat or subtitle") {
                hidePanel()
                if (ScreenFrames.running.value) showRegionSelector() else requestCapture(OverlayCommand.SelectRegion)
            },
        )
        panel.addView(
            design.actionRow(
                "Auto translate",
                if (autoJob?.isActive == true) "On · re-reads when the text changes" else "Off · watches for changes",
            ) {
                hidePanel()
                if (autoJob?.isActive == true) toggleAuto() else if (ScreenFrames.running.value) toggleAuto() else requestCapture(OverlayCommand.ToggleAuto)
            },
        )
        panel.addView(design.divider())
        panel.addView(
            design.actionRow("Open KhaleejiLens", "Wordbook, settings and key setup") {
                hidePanel()
                startActivity(
                    Intent(this@OverlayService, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                )
            },
        )
        panel.addView(
            design.actionRow("Hide bubble", "Stop the overlay until you reopen it") {
                hidePanel()
                scope.launch { settingsRepo.setBubble(false) }
                stopSelf()
            },
        )

        val width = min(design.dp(300f), screenWidth - design.dp(24f))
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

    private fun positionPanel() {
        val panel = panelContainer ?: return
        val params = panelParams ?: return
        val bubbleView = bubble ?: return
        val bubbleP = bubbleParams ?: return
        val width = params.width
        val estimatedHeight = design.dp(300f)
        params.x = (bubbleP.x + bubbleView.width / 2 - width / 2).coerceIn(design.dp(8f), screenWidth - width - design.dp(8f))
        val below = bubbleP.y + bubbleView.height + design.dp(10f)
        params.y = if (below + estimatedHeight < screenHeight) below else (bubbleP.y - estimatedHeight - design.dp(10f)).coerceAtLeast(design.dp(8f))
        runCatching { wm.updateViewLayout(panel, params) }
    }

    private fun hidePanel() {
        panelContainer?.let { runCatching { wm.removeView(it) } }
        panelContainer = null
        panelParams = null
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
            if (settings.autoTranslate) autoJob?.cancel()
            return
        }
        val config = settings.providerConfig(key)
        val sourceText = lines.joinToString("\n")
        try {
            val result = translations.translateLines(lines, targetKey, config)
            lastTranslatedText = sourceText
            val pairs = lines.mapIndexedNotNull { index, line ->
                result[index + 1]?.let { line to it }
            }
            if (pairs.isEmpty()) {
                showCard("Screen translate", emptyList(), "The model returned no usable lines for this screen.")
            } else {
                showCard("${settings.targetFlag} ${settings.targetLabel} · ${pairs.size} lines", pairs, null)
            }
        } catch (e: ProviderException) {
            showCard("Provider error", emptyList(), e.message ?: "The provider rejected the request.")
            autoJob?.cancel()
        }
    }

    // ---------------------------------------------------------------- auto

    private fun toggleAuto() {
        if (autoJob?.isActive == true) {
            autoJob?.cancel()
            autoJob = null
            showCard("Auto translate off", emptyList(), "The lens stops reading the screen until you turn it back on.", error = false)
            return
        }
        if (!ScreenFrames.running.value) {
            requestCapture(OverlayCommand.ToggleAuto)
            return
        }
        lastScreenText = ""
        autoJob = scope.launch {
            showCard("Auto translate on", emptyList(), "Watching this screen. New text is translated once it settles.", error = false)
            while (isActive) {
                delay(AUTO_INTERVAL_MS)
                if (!settings.autoTranslate) continue
                val frame = ScreenFrames.latest(6_000) ?: continue
                val copy = try {
                    frame.copy(Bitmap.Config.ARGB_8888, false)
                } catch (_: Exception) {
                    continue
                }
                val page = try {
                    ocr.recognize(copy)
                } catch (_: Exception) {
                    null
                } finally {
                    copy.recycle()
                }
                val text = TextDiff.cleanOcrText(page?.plainText.orEmpty())
                if (text.isBlank()) continue
                val similarity = TextDiff.similarity(text, lastScreenText)
                if (lastScreenText.isNotBlank() && similarity > 0.92) continue
                if (text == lastTranslatedText) continue
                lastScreenText = text
                val lines = text.lineSequence().filter { it.count { c -> c.isLetter() } >= 2 }.distinct().take(24).toList()
                if (lines.isEmpty()) continue
                if (settings.targetIsArabic) {
                    val latinLines = lines.filter { !com.khaleejilens.domain.engine.ScriptDetector.hasArabic(it) }
                    if (latinLines.isEmpty()) continue
                    translateLines(latinLines, settings.targetKey)
                } else {
                    translateLines(lines, settings.targetKey)
                }
            }
        }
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
            val spacer = Space(this)
            spacer.layoutParams = LinearLayout.LayoutParams(design.dp(8f), 1)
            footer.addView(spacer)
            footer.addView(
                design.ghostButton(if (autoJob?.isActive == true) "Auto: on" else "Auto: off") {
                    if (autoJob?.isActive == true) {
                        toggleAuto()
                    } else if (ScreenFrames.running.value) {
                        toggleAuto()
                    } else {
                        requestCapture(OverlayCommand.ToggleAuto)
                    }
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
        private const val AUTO_INTERVAL_MS = 2_600L
        const val ACTION_SHOW_BUBBLE = "com.khaleejilens.action.SHOW_BUBBLE"
        const val ACTION_STOP = "com.khaleejilens.action.STOP_OVERLAY"

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java).setAction(ACTION_SHOW_BUBBLE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(Intent(context, OverlayService::class.java).setAction(ACTION_STOP))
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
    data object ToggleAuto : OverlayCommand
}

object OverlayCommands {
    private val _flow = kotlinx.coroutines.flow.MutableSharedFlow<OverlayCommand>(extraBufferCapacity = 4)
    val flow: kotlinx.coroutines.flow.SharedFlow<OverlayCommand> = _flow
    fun send(command: OverlayCommand) {
        _flow.tryEmit(command)
    }
}
