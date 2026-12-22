package dev.samuelba.apps.core.model

enum class CodeFormat(val displayName: String, val isTwoDimensional: Boolean) {
    QR_CODE("QR Code", true),
    AZTEC("Aztec", true),
    DATA_MATRIX("Data Matrix", true),
    PDF_417("PDF417", true),
    EAN_13("EAN-13", false),
    EAN_8("EAN-8", false),
    UPC_A("UPC-A", false),
    UPC_E("UPC-E", false),
    CODE_128("Code 128", false),
    CODE_39("Code 39", false),
    CODE_93("Code 93", false),
    ITF("ITF", false),
    CODABAR("Codabar", false),
    UNKNOWN("Unknown", false);

    val isProductCode: Boolean
        get() = this == EAN_13 || this == EAN_8 || this == UPC_A || this == UPC_E

    companion object {
        val barcodeFormats: List<CodeFormat> = listOf(
            CODE_128, EAN_13, EAN_8, UPC_A, UPC_E, CODE_39, CODE_93, ITF, CODABAR,
            DATA_MATRIX, AZTEC, PDF_417,
        )

        fun fromName(name: String): CodeFormat = entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}
