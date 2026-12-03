package com.khaleejilens.accessibility

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.view.View
import com.khaleejilens.overlay.OverlayDesign

/**
 * The Magic Dot: a small emerald bead that sits beside the focused text field. Deliberately
 * smaller than the overlay bubble so it never covers the caret or the send button.
 */
class MagicDotView(context: Context, private val design: OverlayDesign) : View(context) {
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = design.dp(1.2f).toFloat()
        color = 0xB3FFFFFF.toInt()
    }
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = design.dp(12f).toFloat()
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) / 2f - design.dp(2f)
        orb.shader = RadialGradient(
            cx - radius * 0.4f,
            cy - radius * 0.45f,
            radius * 1.6f,
            intArrayOf(design.accent, design.accentDeep, 0xFF06231A.toInt()),
            floatArrayOf(0f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, orb)
        canvas.drawCircle(cx, cy, radius - design.dp(1f), ring)
        canvas.drawText("ع", cx, cy + design.dp(4.5f), glyph)
    }
}
