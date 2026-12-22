package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.model.CodeFormat
import javax.inject.Inject

enum class InputError {
    EMPTY,
    TOO_LONG,
    DIGITS_ONLY,
    WRONG_LENGTH,
    BAD_CHECK_DIGIT,
    BAD_START_DIGIT,
    UNSUPPORTED_CHARACTERS,
}

sealed interface InputValidation {
    data object Valid : InputValidation

    data class Invalid(val error: InputError) : InputValidation
}

class ValidateCodeInputUseCase @Inject constructor() {

    operator fun invoke(value: String, format: CodeFormat): InputValidation {
        if (value.isEmpty()) return InputValidation.Invalid(InputError.EMPTY)
        val error = when (format) {
            CodeFormat.QR_CODE -> maxBytes(value, 2_900)
            CodeFormat.AZTEC -> maxBytes(value, 3_000)
            CodeFormat.DATA_MATRIX -> maxBytes(value, 2_300)
            CodeFormat.PDF_417 -> maxBytes(value, 1_800)
            CodeFormat.EAN_13 -> gtin(value, shortLength = 12)
            CodeFormat.EAN_8 -> gtin(value, shortLength = 7)
            CodeFormat.UPC_A -> gtin(value, shortLength = 11)
            CodeFormat.UPC_E -> upcE(value)
            CodeFormat.ITF -> itf(value)
            CodeFormat.CODE_128 -> linearText(value) { it.code in 32..126 }
            CodeFormat.CODE_39, CodeFormat.CODE_93 -> linearText(value) { it.code in 0..127 }
            CodeFormat.CODABAR -> codabar(value)
            CodeFormat.UNKNOWN -> InputError.UNSUPPORTED_CHARACTERS
        }
        return error?.let(InputValidation::Invalid) ?: InputValidation.Valid
    }

    private fun maxBytes(value: String, limit: Int): InputError? =
        if (value.toByteArray(Charsets.UTF_8).size > limit) InputError.TOO_LONG else null

    private fun gtin(value: String, shortLength: Int): InputError? = when {
        !value.all(Char::isDigit) -> InputError.DIGITS_ONLY
        value.length != shortLength && value.length != shortLength + 1 -> InputError.WRONG_LENGTH
        value.length == shortLength + 1 && checkDigit(value.dropLast(1)) != value.last().digitToInt() ->
            InputError.BAD_CHECK_DIGIT
        else -> null
    }

    private fun upcE(value: String): InputError? = when {
        !value.all(Char::isDigit) -> InputError.DIGITS_ONLY
        value.length != 7 && value.length != 8 -> InputError.WRONG_LENGTH
        value[0] != '0' && value[0] != '1' -> InputError.BAD_START_DIGIT
        value.length == 8 && checkDigit(expandUpcE(value.take(7))) != value.last().digitToInt() ->
            InputError.BAD_CHECK_DIGIT
        else -> null
    }

    private fun itf(value: String): InputError? = when {
        !value.all(Char::isDigit) -> InputError.DIGITS_ONLY
        value.length % 2 != 0 -> InputError.WRONG_LENGTH
        value.length > MAX_LINEAR_LENGTH -> InputError.TOO_LONG
        else -> null
    }

    private fun linearText(value: String, isAllowed: (Char) -> Boolean): InputError? = when {
        value.length > MAX_LINEAR_LENGTH -> InputError.TOO_LONG
        !value.all(isAllowed) -> InputError.UNSUPPORTED_CHARACTERS
        else -> null
    }

    private fun codabar(value: String): InputError? {
        val upper = value.uppercase()
        val hasGuards = upper.length >= 2 && upper.first() in CODABAR_GUARDS && upper.last() in CODABAR_GUARDS
        val body = if (hasGuards) upper.substring(1, upper.length - 1) else upper
        return when {
            value.length > MAX_LINEAR_LENGTH -> InputError.TOO_LONG
            body.isEmpty() -> InputError.EMPTY
            !body.all { it in CODABAR_CHARS } -> InputError.UNSUPPORTED_CHARACTERS
            else -> null
        }
    }

    private fun expandUpcE(upcE: String): String {
        val numberSystem = upcE[0]
        val body = upcE.substring(1, 7)
        val expanded = when (val last = body[5]) {
            '0', '1', '2' -> body.substring(0, 2) + last + "0000" + body.substring(2, 5)
            '3' -> body.substring(0, 3) + "00000" + body.substring(3, 5)
            '4' -> body.substring(0, 4) + "00000" + body[4]
            else -> body.substring(0, 5) + "0000" + last
        }
        return numberSystem + expanded
    }

    companion object {
        private const val MAX_LINEAR_LENGTH = 80
        private const val CODABAR_GUARDS = "ABCD"
        private const val CODABAR_CHARS = "0123456789-$:/.+"

        fun checkDigit(digits: String): Int {
            val sum = digits.reversed().mapIndexed { index, char ->
                char.digitToInt() * if (index % 2 == 0) 3 else 1
            }.sum()
            return (10 - sum % 10) % 10
        }
    }
}
