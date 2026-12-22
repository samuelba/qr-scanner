package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class ValidateCodeInputUseCaseTest {

    private val validate = ValidateCodeInputUseCase()

    private fun errorOf(value: String, format: CodeFormat): InputError? =
        (validate(value, format) as? InputValidation.Invalid)?.error

    @Test
    fun `empty input is rejected for every format`() {
        CodeFormat.entries.forEach { assertEquals(InputError.EMPTY, errorOf("", it)) }
    }

    @Test
    fun `qr accepts long text up to its limit`() {
        assertEquals(null, errorOf("a".repeat(2_900), CodeFormat.QR_CODE))
        assertEquals(InputError.TOO_LONG, errorOf("a".repeat(2_901), CodeFormat.QR_CODE))
    }

    @Test
    fun `ean 13 accepts 12 digits or 13 with a correct check digit`() {
        assertEquals(null, errorOf("400638133393", CodeFormat.EAN_13))
        assertEquals(null, errorOf("4006381333931", CodeFormat.EAN_13))
        assertEquals(InputError.BAD_CHECK_DIGIT, errorOf("4006381333932", CodeFormat.EAN_13))
        assertEquals(InputError.WRONG_LENGTH, errorOf("12345", CodeFormat.EAN_13))
        assertEquals(InputError.DIGITS_ONLY, errorOf("40063813339A", CodeFormat.EAN_13))
    }

    @Test
    fun `ean 8 and upc a lengths`() {
        assertEquals(null, errorOf("9638507", CodeFormat.EAN_8))
        assertEquals(null, errorOf("96385074", CodeFormat.EAN_8))
        assertEquals(null, errorOf("03600029145", CodeFormat.UPC_A))
        assertEquals(null, errorOf("036000291452", CodeFormat.UPC_A))
        assertEquals(InputError.BAD_CHECK_DIGIT, errorOf("036000291453", CodeFormat.UPC_A))
    }

    @Test
    fun `upc e needs a 0 or 1 start and a matching check digit`() {
        assertEquals(null, errorOf("0123456", CodeFormat.UPC_E))
        assertEquals(null, errorOf("01234565", CodeFormat.UPC_E))
        assertEquals(InputError.BAD_CHECK_DIGIT, errorOf("01234567", CodeFormat.UPC_E))
        assertEquals(InputError.BAD_START_DIGIT, errorOf("2123456", CodeFormat.UPC_E))
    }

    @Test
    fun `itf needs an even number of digits`() {
        assertEquals(null, errorOf("1234", CodeFormat.ITF))
        assertEquals(InputError.WRONG_LENGTH, errorOf("123", CodeFormat.ITF))
    }

    @Test
    fun `linear text formats reject unsupported characters`() {
        assertEquals(null, errorOf("SCAN-2027", CodeFormat.CODE_128))
        assertEquals(InputError.UNSUPPORTED_CHARACTERS, errorOf("Grüezi", CodeFormat.CODE_128))
        assertEquals(InputError.UNSUPPORTED_CHARACTERS, errorOf("Ünïcode", CodeFormat.CODE_39))
        assertEquals(InputError.TOO_LONG, errorOf("x".repeat(81), CodeFormat.CODE_93))
    }

    @Test
    fun `codabar allows guards and its own symbols`() {
        assertEquals(null, errorOf("A40156B", CodeFormat.CODABAR))
        assertEquals(null, errorOf("31117013206375", CodeFormat.CODABAR))
        assertEquals(InputError.UNSUPPORTED_CHARACTERS, errorOf("12X4", CodeFormat.CODABAR))
    }

    @Test
    fun `gtin check digit`() {
        assertEquals(1, ValidateCodeInputUseCase.checkDigit("400638133393"))
        assertEquals(2, ValidateCodeInputUseCase.checkDigit("03600029145"))
    }
}
