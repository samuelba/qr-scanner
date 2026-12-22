package dev.samuelba.apps.core.barcode

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import dev.samuelba.apps.core.domain.codec.ExportRequest
import dev.samuelba.apps.core.domain.render.CodeLayout
import kotlin.math.max

internal object CodeBitmapRenderer {

    private const val TARGET_SIZE = 1200

    fun render(request: ExportRequest): Bitmap {
        val matrix = request.matrix
        val linear = matrix.isLinear
        val module = max(if (linear) 3 else 6, TARGET_SIZE / max(matrix.width, matrix.height))
        val codeWidth = matrix.width * module
        val codeHeight = if (linear) (codeWidth * 0.42f).toInt() else matrix.height * module
        val padding = module * if (linear) 10 else 4
        val caption = request.caption?.takeIf(String::isNotBlank)
        val textSize = max(28f, codeWidth * 0.06f)
        val captionHeight = if (caption != null) (textSize * 1.8f).toInt() else 0

        val bitmap = createBitmap(codeWidth + padding * 2, codeHeight + padding * 2 + captionHeight)
        val canvas = Canvas(bitmap)
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = request.style.darkArgb.toInt() }
        val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = request.style.lightArgb.toInt() }
        canvas.drawColor(request.style.lightArgb.toInt())

        val unitY = if (linear) codeHeight.toFloat() else module.toFloat()
        CodeLayout.rects(matrix, request.format, request.style.moduleShape).forEach { rect ->
            val bounds = RectF(
                padding + rect.x * module,
                padding + rect.y * unitY,
                padding + (rect.x + rect.width) * module,
                padding + (rect.y + rect.height) * unitY,
            )
            val radius = rect.cornerRadius * module
            canvas.drawRoundRect(bounds, radius, radius, if (rect.isDark) dark else light)
        }

        if (caption != null) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = request.style.darkArgb.toInt()
                this.textSize = textSize
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                letterSpacing = 0.12f
            }
            canvas.drawText(caption, bitmap.width / 2f, padding + codeHeight + textSize * 1.3f, textPaint)
        }
        return bitmap
    }
}
