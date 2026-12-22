package dev.samuelba.apps.core.domain.codec

import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import dev.samuelba.apps.core.model.CodeStyle
import dev.samuelba.apps.core.model.DetectedCode

interface CodeEncoder {
    fun encode(value: String, format: CodeFormat): Result<CodeMatrix>
}

interface CodeImageReader {
    suspend fun read(imageUri: String): Result<List<DetectedCode>>
}

data class ExportRequest(
    val matrix: CodeMatrix,
    val format: CodeFormat,
    val style: CodeStyle,
    val caption: String?,
    val fileName: String,
)

interface CodeImageExporter {
    /** Saves a PNG to the device's Pictures collection and returns its content uri. */
    suspend fun saveToGallery(request: ExportRequest): Result<String>

    /** Writes a PNG that other apps can read and returns its content uri. */
    suspend fun exportForSharing(request: ExportRequest): Result<String>
}
