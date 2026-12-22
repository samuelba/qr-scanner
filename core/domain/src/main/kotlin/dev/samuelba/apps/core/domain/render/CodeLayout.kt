package dev.samuelba.apps.core.domain.render

import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.ModuleShape

/** A filled rectangle in module units; linear codes use a height of one unit for the full bar. */
data class CodeRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val cornerRadius: Float,
    val isDark: Boolean,
)

object CodeLayout {

    fun rects(matrix: CodeMatrix, format: CodeFormat, shape: ModuleShape): List<CodeRect> = when {
        matrix.isLinear -> runs(matrix, row = 0)
        format == CodeFormat.QR_CODE && shape == ModuleShape.ROUNDED -> roundedQr(matrix)
        else -> (0 until matrix.height).flatMap { runs(matrix, it) }
    }

    private fun runs(matrix: CodeMatrix, row: Int): List<CodeRect> {
        val rects = mutableListOf<CodeRect>()
        var x = 0
        while (x < matrix.width) {
            if (!matrix[x, row]) {
                x++
                continue
            }
            val start = x
            while (x < matrix.width && matrix[x, row]) x++
            rects += CodeRect(start.toFloat(), row.toFloat(), (x - start).toFloat(), 1f, 0f, true)
        }
        return rects
    }

    private fun roundedQr(matrix: CodeMatrix): List<CodeRect> {
        val finders = listOf(0 to 0, matrix.width - FINDER to 0, 0 to matrix.height - FINDER)
        fun inFinder(x: Int, y: Int) = finders.any { (fx, fy) -> x in fx until fx + FINDER && y in fy until fy + FINDER }

        val dots = buildList {
            for (y in 0 until matrix.height) {
                for (x in 0 until matrix.width) {
                    if (matrix[x, y] && !inFinder(x, y)) {
                        add(CodeRect(x + DOT_INSET, y + DOT_INSET, DOT_SIZE, DOT_SIZE, DOT_SIZE * 0.42f, true))
                    }
                }
            }
        }
        val eyes = finders.flatMap { (fx, fy) ->
            listOf(
                CodeRect(fx.toFloat(), fy.toFloat(), 7f, 7f, 2.2f, true),
                CodeRect(fx + 1f, fy + 1f, 5f, 5f, 1.5f, false),
                CodeRect(fx + 2f, fy + 2f, 3f, 3f, 1f, true),
            )
        }
        return eyes + dots
    }

    private const val FINDER = 7
    private const val DOT_INSET = 0.06f
    private const val DOT_SIZE = 0.88f
}
