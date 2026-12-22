package dev.samuelba.apps.core.barcode

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import dev.samuelba.apps.core.domain.codec.CodeImageReader
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.DetectedCode
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject

internal class MlKitCodeImageReader @Inject constructor(
    @ApplicationContext private val context: Context,
) : CodeImageReader {

    override suspend fun read(imageUri: String): Result<List<DetectedCode>> = runCatching {
        val image = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, Uri.parse(imageUri)) }
        val scanner = BarcodeScanning.getClient()
        try {
            scanner.process(image).await().mapNotNull { it.toDetectedCode() }.distinct()
        } finally {
            scanner.close()
        }
    }
}

/**
 * Live camera analyzer. Reports the codes of every analysed frame, the one nearest the viewfinder first,
 * with the frame's time in milliseconds; frames without codes are reported as empty lists.
 */
class BarcodeAnalyzer(
    private val onFrame: (codes: List<DetectedCode>, frameTimeMillis: Long) -> Unit,
) : ImageAnalysis.Analyzer, AutoCloseable {

    private val scanner = BarcodeScanning.getClient()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        val mediaImage = image.image
        if (mediaImage == null) {
            image.close()
            return
        }
        val rotation = image.imageInfo.rotationDegrees
        val (width, height) = if (rotation % 180 == 0) image.width to image.height else image.height to image.width
        val input = InputImage.fromMediaImage(mediaImage, rotation)
        scanner.process(input)
            .addOnSuccessListener { barcodes ->
                val codes = barcodes
                    .sortedBy { barcode ->
                        barcode.boundingBox
                            ?.let { distanceToViewfinder(it.exactCenterX(), it.exactCenterY(), width, height) }
                            ?: Float.MAX_VALUE
                    }
                    .mapNotNull { it.toDetectedCode() }
                onFrame(codes, SystemClock.elapsedRealtime())
            }
            .addOnCompleteListener { image.close() }
    }

    override fun close() = scanner.close()
}

private fun Barcode.toDetectedCode(): DetectedCode? {
    val value = rawValue ?: displayValue ?: return null
    return DetectedCode(value, format.toCodeFormat())
}

private fun Int.toCodeFormat(): CodeFormat = when (this) {
    Barcode.FORMAT_QR_CODE -> CodeFormat.QR_CODE
    Barcode.FORMAT_AZTEC -> CodeFormat.AZTEC
    Barcode.FORMAT_DATA_MATRIX -> CodeFormat.DATA_MATRIX
    Barcode.FORMAT_PDF417 -> CodeFormat.PDF_417
    Barcode.FORMAT_EAN_13 -> CodeFormat.EAN_13
    Barcode.FORMAT_EAN_8 -> CodeFormat.EAN_8
    Barcode.FORMAT_UPC_A -> CodeFormat.UPC_A
    Barcode.FORMAT_UPC_E -> CodeFormat.UPC_E
    Barcode.FORMAT_CODE_128 -> CodeFormat.CODE_128
    Barcode.FORMAT_CODE_39 -> CodeFormat.CODE_39
    Barcode.FORMAT_CODE_93 -> CodeFormat.CODE_93
    Barcode.FORMAT_ITF -> CodeFormat.ITF
    Barcode.FORMAT_CODABAR -> CodeFormat.CODABAR
    else -> CodeFormat.UNKNOWN
}
