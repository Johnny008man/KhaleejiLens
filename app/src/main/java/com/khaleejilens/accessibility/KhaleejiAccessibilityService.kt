package com.khaleejilens.accessibility

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.khaleejilens.MainActivity
import com.khaleejilens.R
import com.khaleejilens.data.repository.TranslationRepository
import com.khaleejilens.data.settings.SettingsRepository
import com.khaleejilens.overlay.OverlayDesign
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Two jobs, both strictly scoped:
 * 1. Magic Dot — follows the focused text field so the user can translate their own draft before sending.
 * 2. Node-text reading — when the overlay asks, return the visible text of the current window without OCR.
 *
 * Received text is only read from the focused field or the visible window the user triggered; nothing
 * is logged or stored except the translation the user asks for.
 */
@AndroidEntryPoint
class KhaleejiAccessibilityService : AccessibilityService() {

    @Inject lateinit var settingsRepo: SettingsRepository
    @Inject lateinit var translations: TranslationRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var wm: WindowManager
    private lateinit var design: OverlayDesign
    private var dot: View? = null
    private var dotParams: WindowManager.LayoutParams? = null
    private var bubble: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var working: Job? = null
    private var magicDotEnabled = false
    private var screenHeight = 0
    private var screenWidth = 0

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WindowManager::class.java)
        design = OverlayDesign(this)
        val metrics = DisplayMetrics().also {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(it)
        }
        screenHeight = metrics.heightPixels
        screenWidth = metrics.widthPixels
        scope.launch {
            settingsRepo.settings.collect { settings ->
                magicDotEnabled = settings.magicDotEnabled
                if (!magicDotEnabled) removeDot()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !magicDotEnabled) return
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_FOCUSED,
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
            -> {
                val source = event.source ?: return
                if (!source.isEditable) return
                if (source.packageName == packageName) return
                showDot(source)
            }
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (dot?.isAttachedToWindow == true) {
                    val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                    if (focused == null) removeDot()
                }
            }
        }
    }

    override fun onInterrupt() {
        removeDot()
    }

    override fun onDestroy() {
        instance = null
        removeDot()
        dismissResult()
        scope.cancel()
        super.onDestroy()
    }

    private fun showDot(node: AccessibilityNodeInfo) {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() == 0 || rect.height() == 0) return
        removeDot()
        val size = design.dp(38f)
        val view = MagicDotView(this, design)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (rect.right - size - design.dp(6f)).coerceAtLeast(0)
            y = (rect.top + (rect.height() - size) / 2).coerceIn(0, screenHeight - size)
        }
        view.setOnClickListener { translateFocusedField(node) }
        runCatching { wm.addView(view, params) }
        dot = view
        dotParams = params
    }

    private fun removeDot() {
        dot?.let { runCatching { wm.removeView(it) } }
        dot = null
        dotParams = null
    }

    private fun translateFocusedField(fallback: AccessibilityNodeInfo) {
        val focused = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: fallback
        val text = focused.text?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            Toast.makeText(this, "Type your draft first, then tap the dot.", Toast.LENGTH_SHORT).show()
            return
        }
        dot?.let { runCatching { wm.removeView(it) } }
        dot = null
        working?.cancel()
        working = scope.launch {
            val settings = settingsRepo.current()
            val key = settingsRepo.readKey(settings.provider)
            if (key.isBlank()) {
                Toast.makeText(this@KhaleejiAccessibilityService, "Add a provider key in KhaleejiLens settings.", Toast.LENGTH_LONG).show()
                return@launch
            }
            showBubble(loading = true, text = "Translating…")
            val translated = try {
                translations.translateTextInline(text, settings.targetDialect.id, settings.providerConfig(key), accuracy = settings.accuracy)
            } catch (e: Exception) {
                dismissResult()
                Toast.makeText(this@KhaleejiAccessibilityService, e.message ?: "Translation failed.", Toast.LENGTH_LONG).show()
                return@launch
            }
            if (translated.isNullOrBlank()) {
                dismissResult()
                Toast.makeText(this@KhaleejiAccessibilityService, "No translation came back.", Toast.LENGTH_SHORT).show()
                return@launch
            }
            showBubble(
                loading = false,
                text = translated,
                source = text,
                onReplace = { replaceFieldText(focused, translated, text) },
            )
        }
    }

    private fun replaceFieldText(node: AccessibilityNodeInfo, translated: String, source: String) {
        if (!node.refresh() || node.text?.toString()?.trim() != source) {
            Toast.makeText(this, "That field changed; translate again.", Toast.LENGTH_SHORT).show()
            return
        }
        val arguments = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, translated)
        }
        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        if (ok) {
            dismissResult()
            Toast.makeText(this, "Replaced with $translated", Toast.LENGTH_SHORT).show()
        } else {
            val clipboard = getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("KhaleejiLens", translated))
            dismissResult()
            Toast.makeText(this, "Field is read-only — copied to clipboard instead.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showBubble(
        loading: Boolean,
        text: String,
        source: String? = null,
        onReplace: (() -> Unit)? = null,
    ) {
        dismissResult()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = design.card(16f, design.background, design.border)
            setPadding(design.dp(14f), design.dp(12f), design.dp(12f), design.dp(10f))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(
            design.textView(if (loading) "Magic Dot" else "Ready to send", 11f, design.muted, bold = true).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            },
        )
        val close = design.textView("✕", 13f, design.muted).apply {
            gravity = Gravity.CENTER
            setPadding(design.dp(8f), 0, design.dp(2f), 0)
            setOnClickListener { dismissResult() }
        }
        top.addView(close)
        column.addView(top)
        source?.let {
            val sourceView = design.textView(it, 11.5f, design.muted)
            sourceView.maxLines = 2
            column.addView(sourceView)
        }
        column.addView(
            if (loading) design.textView(text, 14f, design.muted) else design.arabicView(text, 17f, design.text),
        )
        if (!loading) {
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(0, design.dp(8f), 0, 0)
            }
            onReplace?.let { replace ->
                actions.addView(
                    design.primaryButton("Replace text") {
                        replace()
                    }.apply { textSize = 12.5f },
                )
                actions.addView(View(this).apply { minimumWidth = design.dp(8f) })
            }
            actions.addView(
                design.ghostButton("Copy") {
                    val clipboard = getSystemService(ClipboardManager::class.java)
                    clipboard.setPrimaryClip(ClipData.newPlainText("KhaleejiLens", text))
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
                }.apply { textSize = 12.5f },
            )
            column.addView(actions)
        }

        val width = (screenWidth * 0.78f).toInt().coerceIn(design.dp(240f), design.dp(360f))
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = design.dp(12f)
            y = design.dp(90f)
        }
        runCatching { wm.addView(column, params) }
        bubble = column
        bubbleParams = params
    }

    private fun dismissResult() {
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        bubbleParams = null
    }

    /**
     * Overlay support: visible text from the active window's node tree. Returns null when the app
     * blocks node exposure (games, some social apps), which is the signal to fall back to OCR.
     */
    fun readVisibleText(): String? {
        val root = rootInActiveWindow ?: return null
        val builder = StringBuilder()
        collectText(root, builder, 0)
        return builder.toString().trim().ifEmpty { null }
    }

    private fun collectText(node: AccessibilityNodeInfo, builder: StringBuilder, depth: Int) {
        if (depth > 40 || builder.length > 6_000) return
        val text = node.text?.toString()
        if (!text.isNullOrBlank()) {
            builder.appendLine(text)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectText(child, builder, depth + 1)
        }
    }

    companion object {
        @Volatile
        var instance: KhaleejiAccessibilityService? = null
            private set

        fun currentText(): String? = instance?.readVisibleText()
    }
}
