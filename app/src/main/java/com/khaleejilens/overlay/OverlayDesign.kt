package com.khaleejilens.overlay

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView

import com.khaleejilens.R

/**
 * Overlay widgets are plain views on purpose: they live in WindowManager windows owned by services,
 * with no Activity lifecycle, so ComposeView would need lifecycle plumbing for no gain.
 * Colours mirror the in-app palette.
 */
class OverlayDesign(private val context: Context) {
    private val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

    val background: Int = if (night) 0xF2111A17.toInt() else 0xFAFFFFFF.toInt()
    val surfaceAlt: Int = if (night) 0xFF17221E.toInt() else 0xFFF4EFE4.toInt()
    val text: Int = if (night) 0xFFF1EFE7.toInt() else 0xFF101917.toInt()
    val muted: Int = if (night) 0xFF9BAAA2.toInt() else 0xFF586A62.toInt()
    val accent: Int = if (night) 0xFF4BD9A6.toInt() else 0xFF0C7A5D.toInt()
    val accentDeep: Int = if (night) 0xFF2FB584.toInt() else 0xFF075440.toInt()
    val onAccent: Int = if (night) 0xFF04231A.toInt() else 0xFFFFFFFF.toInt()
    val border: Int = if (night) 0xFF26352F.toInt() else 0xFFE2D9C7.toInt()
    val warning: Int = if (night) 0xFFF0A15A.toInt() else 0xFF9A5A08.toInt()
    val danger: Int = if (night) 0xFFFF8A80.toInt() else 0xFFB3261E.toInt()

    fun dp(value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

    fun alpha(color: Int, factor: Float): Int = Color.argb(
        (Color.alpha(color) * factor).toInt().coerceIn(0, 255),
        Color.red(color),
        Color.green(color),
        Color.blue(color),
    )

    fun card(radiusDp: Float = 18f, color: Int = background, stroke: Int = border): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (stroke != 0) setStroke(dp(1f), stroke)
        }

    fun pill(color: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(999f).toFloat()
        setColor(color)
    }

    fun textView(value: String, sizeSp: Float, color: Int = text, bold: Boolean = false): TextView =
        TextView(context).apply {
            text = value
            textSize = sizeSp
            setTextColor(color)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setLineSpacing(0f, 1.25f)
        }

    fun arabicView(value: String, sizeSp: Float, color: Int = text): TextView =
        TextView(context).apply {
            text = value
            textSize = sizeSp
            setTextColor(color)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            gravity = Gravity.START
            includeFontPadding = false
            setLineSpacing(0f, 1.45f)
        }

    fun actionRow(title: String, subtitle: String? = null, onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), dp(11f), dp(16f), dp(11f))
            isClickable = true
            isFocusable = true
            minimumHeight = dp(48f)
        }
        val dot = View(context).apply {
            background = pill(accent)
            layoutParams = LinearLayout.LayoutParams(dp(7f), dp(7f)).apply { marginEnd = dp(12f) }
        }
        row.addView(dot)
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        column.addView(textView(title, 14.5f, text, bold = true))
        subtitle?.let {
            val sub = textView(it, 11.5f, muted)
            sub.setPadding(0, dp(2f), 0, 0)
            column.addView(sub)
        }
        row.addView(column)
        row.setOnClickListener { onClick() }
        row.setBackgroundColor(0)
        return row
    }

    fun divider(): View = View(context).apply {
        setBackgroundColor(border)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1f))
    }

    fun primaryButton(title: String, onClick: () -> Unit): TextView =
        textView(title, 13.5f, onAccent, bold = true).apply {
            background = card(14f, accent, 0)
            gravity = Gravity.CENTER
            setPadding(dp(18f), dp(12f), dp(18f), dp(12f))
            minHeight = dp(44f)
            setOnClickListener { onClick() }
        }

    fun ghostButton(title: String, color: Int = muted, onClick: () -> Unit): TextView =
        textView(title, 13f, color, bold = true).apply {
            background = card(14f, surfaceAlt, 0)
            gravity = Gravity.CENTER
            setPadding(dp(14f), dp(11f), dp(14f), dp(11f))
            minHeight = dp(44f)
            setOnClickListener { onClick() }
        }

    /** One action in the bubble panel: a drawn colour tile with a two-line label under it. */
    fun iconTile(glyph: LensGlyph, label: String, onClick: () -> Unit): LinearLayout {
        val tile = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true
            isFocusable = true
            contentDescription = label
            setPadding(dp(4f), dp(10f), dp(4f), dp(10f))
            setOnClickListener { onClick() }
        }
        tile.addView(GlyphTileView(context, this, glyph), LinearLayout.LayoutParams(dp(44f), dp(44f)))
        val caption = textView(label, 11.5f, text).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            setLineSpacing(0f, 1.08f)
            setPadding(0, dp(7f), 0, 0)
        }
        tile.addView(caption, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return tile
    }
}

/** The floating lens: emerald orb, glass ring, and a small activity arc while working. */
class BubbleView(context: Context, private val design: OverlayDesign) : View(context) {
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = design.dp(1.5f).toFloat()
        color = design.accent
    }
    private val glass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = design.dp(2f).toFloat()
        color = Color.argb(210, 255, 255, 255)
    }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = design.dp(17f).toFloat()
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    var working: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) / 2f - design.dp(2f)
        orb.shader = RadialGradient(
            cx - radius * 0.35f,
            cy - radius * 0.4f,
            radius * 1.4f,
            intArrayOf(design.accentDeep, design.accent, 0xFF06231A.toInt()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, orb)
        canvas.drawCircle(cx, cy, radius - design.dp(1f), ring)
        val lensRadius = radius * 0.42f
        canvas.drawCircle(cx, cy, lensRadius, glass)
        canvas.drawText("ع", cx, cy + design.dp(6.5f), glyph)
        if (working) {
            canvas.drawArc(
                RectF(cx - lensRadius, cy - lensRadius, cx + lensRadius, cy + lensRadius),
                -90f,
                220f,
                false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    strokeWidth = design.dp(2f).toFloat()
                    style = Paint.Style.STROKE
                },
            )
        }
    }
}

/** Free-drag region selector: press, drag a rectangle, lift to translate that area. */
class RegionSelectorView(context: Context, private val design: OverlayDesign) : View(context) {
    var onSelected: ((RectF) -> Unit)? = null
    private var startX = 0f
    private var startY = 0f
    private var currentX = 0f
    private var currentY = 0f
    private var dragging = false

    private val scrim = Paint().apply { color = Color.argb(120, 4, 10, 8) }
    private val selection = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(26, 75, 217, 166)
    }
    private val selectionEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = design.dp(2f).toFloat()
        color = design.accent
        pathEffect = android.graphics.DashPathEffect(floatArrayOf(design.dp(9f).toFloat(), design.dp(6f).toFloat()), 0f)
    }
    private val hint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = design.dp(14f).toFloat()
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrim)
        if (dragging) {
            val left = minOf(startX, currentX)
            val top = minOf(startY, currentY)
            val right = maxOf(startX, currentX)
            val bottom = maxOf(startY, currentY)
            canvas.drawRoundRect(RectF(left, top, right, bottom), design.dp(10f).toFloat(), design.dp(10f).toFloat(), selection)
            canvas.drawRoundRect(RectF(left, top, right, bottom), design.dp(10f).toFloat(), design.dp(10f).toFloat(), selectionEdge)
        } else {
            canvas.drawText("Drag a box over the text", width / 2f, height / 2f, hint)
            canvas.drawText("Lift your finger to translate", width / 2f, height / 2f + design.dp(24f), hint)
        }
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.action) {
            android.view.MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                currentX = event.x
                currentY = event.y
                dragging = true
                invalidate()
                return true
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                currentX = event.x
                currentY = event.y
                invalidate()
                return true
            }
            android.view.MotionEvent.ACTION_UP -> {
                dragging = false
                invalidate()
                val left = minOf(startX, currentX).coerceAtLeast(0f)
                val top = minOf(startY, currentY).coerceAtLeast(0f)
                val right = maxOf(startX, currentX).coerceAtMost(width.toFloat())
                val bottom = maxOf(startY, currentY).coerceAtMost(height.toFloat())
                if (right - left > design.dp(24f) && bottom - top > design.dp(16f)) {
                    onSelected?.invoke(RectF(left, top, right, bottom))
                }
                return true
            }
        }
        return true
    }
}

internal fun TextView.applySingleLine() {
    maxLines = 1
    ellipsize = TextUtils.TruncateAt.END
}

/** Three diagonal strokes in the card corner; the service turns its drag into a new card size. */
class ResizeGripView(context: Context, private val design: OverlayDesign) : View(context) {

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = design.muted
        style = Paint.Style.STROKE
        strokeWidth = design.dp(1.4f).toFloat()
        strokeCap = Paint.Cap.ROUND
    }

    init {
        isClickable = true
        contentDescription = context.getString(R.string.transcript_resize)
    }

    override fun onDraw(canvas: Canvas) {
        val base = (minOf(width, height) - design.dp(4f)).toFloat()
        val step = design.dp(5f).toFloat()
        val length = design.dp(7f).toFloat()
        repeat(3) { index ->
            val edge = base - index * step
            canvas.drawLine(edge - length, edge, edge, edge - length, stroke)
        }
    }
}
