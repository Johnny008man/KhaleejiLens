package com.khaleejilens.ocr

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class OcrLine(
    val text: String,
    val box: Rect,
    val angle: Float = 0f,
)

data class OcrPage(
    val lines: List<OcrLine>,
    val script: String,
    val scale: Float,
    val arabicUnsupported: Boolean = false,
) {
    val plainText: String get() = lines.joinToString("\n") { it.text }
}

/**
 * ML Kit recognition on the JVM side of the app.
 *
 * ML Kit Text Recognition v2 ships Latin, Chinese, Devanagari, Japanese and Korean models only —
 * there is no Arabic-script model (com.google.mlkit:text-recognition-arabic does not exist), so
 * this engine runs the Latin recogniser for every capture. Arabic glyphs come back as noise at
 * best, which [recognize] reports through [OcrPage.arabicUnsupported] so the UI can say so
 * instead of claiming the frame was empty.
 */
@Singleton
class OcrEngine @Inject constructor() {

    private val latin: TextRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun recognize(bitmap: Bitmap, forceArabic: Boolean = false): OcrPage {
        val scale = scaleFactor(bitmap)
        val input = InputImage.fromBitmap(bitmap, 0)
        val page = run(input, latin, scale) ?: OcrPage(emptyList(), "none", scale)
        return page.copy(arabicUnsupported = forceArabic || looksArabic(page.plainText))
    }

    private suspend fun run(input: InputImage, recognizer: TextRecognizer, scale: Float): OcrPage? {
        val result = try {
            recognizer.process(input).await()
        } catch (_: Exception) {
            return null
        }
        val lines = ArrayList<OcrLine>()
        result.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val text = normalize(line.text)
                if (text.isBlank()) return@forEach
                val b = line.boundingBox ?: return@forEach
                lines += OcrLine(
                    text = text,
                    box = Rect(
                        (b.left * scale).toInt(),
                        (b.top * scale).toInt(),
                        (b.right * scale).toInt(),
                        (b.bottom * scale).toInt(),
                    ),
                    angle = line.angle,
                )
            }
        }
        // Reading order: top to bottom, then left to right.
        lines.sortWith(compareBy({ it.box.top }, { it.box.left }))
        return OcrPage(lines = lines, script = "latin", scale = scale)
    }

    /** True when the frame is mostly Arabic script, which this engine cannot read. */
    private fun looksArabic(text: String): Boolean {
        val letters = text.count { it.isLetter() }
        if (letters == 0) return false
        val arabic = text.count { ch -> ch in '\u0600'..'\u06FF' || ch in '\u0750'..'\u077F' }
        return arabic * 2 > letters
    }

    private fun normalize(raw: String): String = raw
        .replace('\u200f', ' ')
        .replace('\u200e', ' ')
        .replace(Regex("\\s+"), " ")
        .trim()

    /** Screen bitmaps are huge; OCR at ~1280 px wide and map boxes back with the scale factor. */
    private fun scaleFactor(bitmap: Bitmap): Float {
        val longest = maxOf(bitmap.width, bitmap.height)
        return if (longest <= 1280) 1f else longest / 1280f
    }

    fun close() {
        latin.close()
    }
}
