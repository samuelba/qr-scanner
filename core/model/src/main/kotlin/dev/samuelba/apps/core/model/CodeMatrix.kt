package dev.samuelba.apps.core.model

class CodeMatrix(
    val width: Int,
    val height: Int,
    private val bits: BooleanArray,
) {
    init {
        require(width > 0 && height > 0) { "Matrix must not be empty" }
        require(bits.size == width * height) { "Bits do not match matrix size" }
    }

    val isLinear: Boolean get() = height == 1

    operator fun get(x: Int, y: Int): Boolean = bits[y * width + x]

    companion object {
        fun of(width: Int, height: Int, isDark: (x: Int, y: Int) -> Boolean): CodeMatrix =
            CodeMatrix(width, height, BooleanArray(width * height) { isDark(it % width, it / width) })
    }
}

enum class ModuleShape { SQUARE, ROUNDED }

data class CodeStyle(
    val darkArgb: Long = 0xFF15112E,
    val lightArgb: Long = 0xFFFFFFFF,
    val moduleShape: ModuleShape = ModuleShape.SQUARE,
)
