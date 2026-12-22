package dev.samuelba.apps.core.barcode

import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZxingCodeEncoderTest {

    private val encoder = ZxingCodeEncoder()

    @Test
    fun `every creatable format round trips through a reader`() {
        val samples = mapOf(
            CodeFormat.QR_CODE to "https://example.com/hello?x=1",
            CodeFormat.AZTEC to "Aztec sample",
            CodeFormat.DATA_MATRIX to "DM sample 123",
            CodeFormat.PDF_417 to "PDF417 sample",
            CodeFormat.EAN_13 to "4006381333931",
            CodeFormat.EAN_8 to "96385074",
            CodeFormat.UPC_A to "036000291452",
            CodeFormat.UPC_E to "01234565",
            CodeFormat.CODE_128 to "SCAN-2027",
            CodeFormat.CODE_39 to "SCAN 39",
            CodeFormat.CODE_93 to "SCAN93",
            CodeFormat.ITF to "12345678",
            CodeFormat.CODABAR to "A40156B",
        )
        samples.forEach { (format, value) ->
            val matrix = encoder.encode(value, format).getOrThrow()
            val decoded = decode(matrix, format)
            val expected = if (format == CodeFormat.CODABAR) value.drop(1).dropLast(1) else value
            assertEquals("$format", expected, decoded)
        }
    }

    @Test
    fun `unicode text works in a qr code`() {
        val value = "Grüezi 👋 Zürich"
        assertEquals(value, decode(encoder.encode(value, CodeFormat.QR_CODE).getOrThrow(), CodeFormat.QR_CODE))
    }

    @Test
    fun `linear codes produce a single row`() {
        val matrix = encoder.encode("SCAN", CodeFormat.CODE_128).getOrThrow()
        assertTrue(matrix.isLinear)
    }

    @Test
    fun `unknown format fails instead of crashing`() {
        assertTrue(encoder.encode("x", CodeFormat.UNKNOWN).isFailure)
    }

    private fun decode(matrix: CodeMatrix, format: CodeFormat): String {
        val module = if (matrix.isLinear) 3 else 6
        val quiet = if (matrix.isLinear) 30 else 24
        val height = if (matrix.isLinear) 120 else matrix.height * module
        val source = MatrixLuminance(matrix, module, quiet, height)
        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(requireNotNull(format.toZxing())),
            DecodeHintType.TRY_HARDER to true,
        )
        return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints).text
    }

    private class MatrixLuminance(
        private val matrix: CodeMatrix,
        private val module: Int,
        private val quiet: Int,
        private val codeHeight: Int,
    ) : LuminanceSource(matrix.width * module + quiet * 2, codeHeight + quiet * 2) {

        private fun pixel(x: Int, y: Int): Byte {
            val mx = (x - quiet).floorDiv(module)
            val inside = x >= quiet && y >= quiet && y < quiet + codeHeight && mx < matrix.width
            if (!inside) return WHITE
            val my = if (matrix.isLinear) 0 else ((y - quiet) / module).coerceAtMost(matrix.height - 1)
            return if (matrix[mx, my]) BLACK else WHITE
        }

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row != null && row.size >= width) row else ByteArray(width)
            for (x in 0 until width) out[x] = pixel(x, y)
            return out
        }

        override fun getMatrix(): ByteArray = ByteArray(width * height) { pixel(it % width, it / width) }

        private companion object {
            const val WHITE: Byte = 0xFF.toByte()
            const val BLACK: Byte = 0
        }
    }
}
