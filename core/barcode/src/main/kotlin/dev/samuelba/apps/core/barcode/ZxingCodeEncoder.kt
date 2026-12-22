package dev.samuelba.apps.core.barcode

import dev.samuelba.apps.core.domain.codec.CodeEncoder
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import javax.inject.Inject

internal class ZxingCodeEncoder @Inject constructor() : CodeEncoder {

    override fun encode(value: String, format: CodeFormat): Result<CodeMatrix> = runCatching {
        val zxingFormat = requireNotNull(format.toZxing()) { "Cannot create $format" }
        val hints = buildMap<EncodeHintType, Any> {
            put(EncodeHintType.MARGIN, 0)
            if (format == CodeFormat.QR_CODE) put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            if (format.isTwoDimensional && !Charsets.ISO_8859_1.newEncoder().canEncode(value)) {
                put(EncodeHintType.CHARACTER_SET, Charsets.UTF_8.name())
            }
        }
        val bits = MultiFormatWriter().encode(value, zxingFormat, 0, 0, hints)
        CodeMatrix.of(bits.width, bits.height) { x, y -> bits[x, y] }
    }
}

internal fun CodeFormat.toZxing(): BarcodeFormat? = when (this) {
    CodeFormat.QR_CODE -> BarcodeFormat.QR_CODE
    CodeFormat.AZTEC -> BarcodeFormat.AZTEC
    CodeFormat.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
    CodeFormat.PDF_417 -> BarcodeFormat.PDF_417
    CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
    CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
    CodeFormat.UPC_A -> BarcodeFormat.UPC_A
    CodeFormat.UPC_E -> BarcodeFormat.UPC_E
    CodeFormat.CODE_128 -> BarcodeFormat.CODE_128
    CodeFormat.CODE_39 -> BarcodeFormat.CODE_39
    CodeFormat.CODE_93 -> BarcodeFormat.CODE_93
    CodeFormat.ITF -> BarcodeFormat.ITF
    CodeFormat.CODABAR -> BarcodeFormat.CODABAR
    CodeFormat.UNKNOWN -> null
}
