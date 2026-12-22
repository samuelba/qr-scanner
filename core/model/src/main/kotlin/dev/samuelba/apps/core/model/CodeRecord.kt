package dev.samuelba.apps.core.model

enum class CodeSource { SCANNED, CREATED }

data class CodeRecord(
    val id: Long,
    val rawValue: String,
    val format: CodeFormat,
    val source: CodeSource,
    val createdAtMillis: Long,
    val isFavorite: Boolean,
)

data class DetectedCode(
    val rawValue: String,
    val format: CodeFormat,
)
