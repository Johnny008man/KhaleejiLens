package com.khaleejilens.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Action glyphs for the bubble panel, drawn so they follow the overlay palette. */
enum class LensGlyph { SCREEN, REGION, TRANSLATE, TRANSCRIPT, AUTO, COPY, OPEN, STOP }

/**
 * A rounded colour tile with a white glyph, sized by its layout parameters. Drawing instead of
 * bundling bitmaps keeps the overlay a single small APK and keeps every glyph crisp at any density.
 */
class GlyphTileView(context: Context, private val design: OverlayDesign, private val glyph: LensGlyph) : View(context) {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFFFFFFF.toInt()
    }
    private val solid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val box = RectF()
    private val arc = RectF()
    private val path = Path()

    override fun onDraw(canvas: Canvas) {
        val side = minOf(width, height).toFloat()
        val left = (width - side) / 2f
        val top = (height - side) / 2f
        box.set(left, top, left + side, top + side)
        fill.color = tint()
        fill.alpha = if (isPressed) 200 else 255
        canvas.drawRoundRect(box, side * 0.3f, side * 0.3f, fill)

        val unit = side / 24f
        val offsetX = left + 4f * unit
        val offsetY = top + 4f * unit
        stroke.strokeWidth = 1.7f * unit
        when (glyph) {
            LensGlyph.SCREEN -> drawScreen(canvas, offsetX, offsetY, unit)
            LensGlyph.REGION -> drawRegion(canvas, offsetX, offsetY, unit)
            LensGlyph.TRANSLATE -> drawTranslate(canvas, offsetX, offsetY, unit)
            LensGlyph.TRANSCRIPT -> drawTranscript(canvas, offsetX, offsetY, unit)
            LensGlyph.AUTO -> drawAuto(canvas, offsetX, offsetY, unit)
            LensGlyph.COPY -> drawCopy(canvas, offsetX, offsetY, unit)
            LensGlyph.OPEN -> drawOpen(canvas, offsetX, offsetY, unit)
            LensGlyph.STOP -> canvas.drawRoundRect(offsetX + 4.4f * unit, offsetY + 4.4f * unit, offsetX + 11.6f * unit, offsetY + 11.6f * unit, 1.4f * unit, 1.4f * unit, solid)
        }
    }

    private fun tint(): Int = when (glyph) {
        LensGlyph.SCREEN -> design.accent
        LensGlyph.REGION -> 0xFF2E5BDB.toInt()
        LensGlyph.TRANSLATE -> design.accent
        LensGlyph.TRANSCRIPT -> 0xFF6A3DE8.toInt()
        LensGlyph.AUTO -> 0xFFB57500.toInt()
        LensGlyph.COPY -> 0xFFC23A66.toInt()
        LensGlyph.OPEN -> design.accentDeep
        LensGlyph.STOP -> design.danger
    }

    private fun drawScreen(canvas: Canvas, x: Float, y: Float, u: Float) {
        canvas.drawRoundRect(x + 0.8f * u, y + 2.2f * u, x + 15.2f * u, y + 11.8f * u, 1.8f * u, 1.8f * u, stroke)
        canvas.drawLine(x + 5.5f * u, y + 14.2f * u, x + 10.5f * u, y + 14.2f * u, stroke)
    }

    private fun drawRegion(canvas: Canvas, x: Float, y: Float, u: Float) {
        val arm = 3.4f * u
        val left = x + 0.9f * u
        val top = y + 0.9f * u
        val right = x + 15.1f * u
        val bottom = y + 15.1f * u
        path.reset()
        path.moveTo(left, top + arm); path.lineTo(left, top); path.lineTo(left + arm, top)
        path.moveTo(right - arm, top); path.lineTo(right, top); path.lineTo(right, top + arm)
        path.moveTo(right, bottom - arm); path.lineTo(right, bottom); path.lineTo(right - arm, bottom)
        path.moveTo(left + arm, bottom); path.lineTo(left, bottom); path.lineTo(left, bottom - arm)
        canvas.drawPath(path, stroke)
        canvas.drawLine(x + 8f * u, y + 5.4f * u, x + 8f * u, y + 10.6f * u, stroke)
        canvas.drawLine(x + 5.4f * u, y + 8f * u, x + 10.6f * u, y + 8f * u, stroke)
    }

    private fun drawTranscript(canvas: Canvas, x: Float, y: Float, u: Float) {
        canvas.drawRoundRect(x + 0.8f * u, y + 3f * u, x + 15.2f * u, y + 13f * u, 1.6f * u, 1.6f * u, stroke)
        canvas.drawLine(x + 3.6f * u, y + 6.9f * u, x + 12.4f * u, y + 6.9f * u, stroke)
        canvas.drawLine(x + 3.6f * u, y + 9.9f * u, x + 9.8f * u, y + 9.9f * u, stroke)
    }

    private fun drawTranslate(canvas: Canvas, x: Float, y: Float, u: Float) {
        path.reset()
        path.moveTo(x + 1.6f * u, y + 14.2f * u)
        path.lineTo(x + 5.4f * u, y + 2.2f * u)
        path.lineTo(x + 9.2f * u, y + 14.2f * u)
        path.moveTo(x + 3f * u, y + 9.8f * u)
        path.lineTo(x + 7.8f * u, y + 9.8f * u)
        canvas.drawPath(path, stroke)
        path.reset()
        path.moveTo(x + 11.2f * u, y + 8.4f * u)
        path.lineTo(x + 15.4f * u, y + 8.4f * u)
        path.moveTo(x + 13.2f * u, y + 6.2f * u)
        path.lineTo(x + 15.4f * u, y + 8.4f * u)
        path.lineTo(x + 13.2f * u, y + 10.6f * u)
        canvas.drawPath(path, stroke)
    }

    private fun drawAuto(canvas: Canvas, x: Float, y: Float, u: Float) {
        arc.set(x + 2.6f * u, y + 2.6f * u, x + 13.4f * u, y + 13.4f * u)
        canvas.drawArc(arc, -55f, 138f, false, stroke)
        canvas.drawArc(arc, 125f, 138f, false, stroke)
        arrowHead(canvas, x + 12.9f * u, y + 1.9f * u, u, -55f + 138f)
        arrowHead(canvas, x + 3.1f * u, y + 14.1f * u, u, 125f + 138f)
    }

    private fun arrowHead(canvas: Canvas, x: Float, y: Float, u: Float, angle: Float) {
        val head = 2.4f * u
        val rad = Math.toRadians(angle.toDouble())
        val dx = Math.cos(rad).toFloat()
        val dy = Math.sin(rad).toFloat()
        path.reset()
        path.moveTo(x, y)
        path.lineTo(x - head * dx + head * 0.55f * dy, y - head * dy - head * 0.55f * dx)
        canvas.drawPath(path, stroke)
    }

    private fun drawCopy(canvas: Canvas, x: Float, y: Float, u: Float) {
        canvas.drawRoundRect(x + 0.9f * u, y + 0.9f * u, x + 10.3f * u, y + 10.3f * u, 1.6f * u, 1.6f * u, stroke)
        canvas.drawRoundRect(x + 5.7f * u, y + 5.7f * u, x + 15.1f * u, y + 15.1f * u, 1.6f * u, 1.6f * u, stroke)
    }

    private fun drawOpen(canvas: Canvas, x: Float, y: Float, u: Float) {
        path.reset()
        path.moveTo(x + 8f * u, y + 1.2f * u)
        path.lineTo(x + 14.8f * u, y + 6.2f * u)
        path.lineTo(x + 14.8f * u, y + 14.6f * u)
        path.lineTo(x + 1.2f * u, y + 14.6f * u)
        path.lineTo(x + 1.2f * u, y + 6.2f * u)
        path.close()
        canvas.drawPath(path, stroke)
        path.reset()
        path.moveTo(x + 6f * u, y + 14.6f * u)
        path.lineTo(x + 6f * u, y + 9.4f * u)
        path.lineTo(x + 10f * u, y + 9.4f * u)
        path.lineTo(x + 10f * u, y + 14.6f * u)
        canvas.drawPath(path, stroke)
    }
}
