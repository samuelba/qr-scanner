package dev.samuelba.apps.core.domain.usecase

import dev.samuelba.apps.core.domain.codec.CodeEncoder
import dev.samuelba.apps.core.model.CodeFormat
import dev.samuelba.apps.core.model.CodeMatrix
import javax.inject.Inject

sealed interface Generation {
    data class Success(val matrix: CodeMatrix) : Generation

    data class Invalid(val error: InputError) : Generation

    data object Failed : Generation
}

class GenerateCodeUseCase @Inject constructor(
    private val validate: ValidateCodeInputUseCase,
    private val encoder: CodeEncoder,
) {
    operator fun invoke(value: String, format: CodeFormat): Generation =
        when (val validation = validate(value, format)) {
            is InputValidation.Invalid -> Generation.Invalid(validation.error)
            InputValidation.Valid -> encoder.encode(value, format).fold(
                onSuccess = { Generation.Success(it) },
                onFailure = { Generation.Failed },
            )
        }
}
