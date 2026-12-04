package io.github.nakulov.standards.detekt

import dev.detekt.api.Config
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class RequiredSerialNameSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "классы: ${case.arg2}" },
        case(
            arg1 = makeUnnamedFieldsFindings(),
            arg2 = "поле, свойство тела, свойство с with и константа enum без @SerialName",
            arg3 = UNNAMED_FIELDS_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "с @SerialName, @Transient, get(), by lazy",
            arg3 = NAMED_FIELDS_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "@Serializable(with) на классе",
            arg3 = CLASS_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "без @Serializable",
            arg3 = NOT_SERIALIZABLE_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "abstract val и свойство interface",
            arg3 = ABSTRACT_FIELDS_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "параметр конструктора без val и var",
            arg3 = PLAIN_PARAMETER_CODE,
        ),
    ) { expected, _, code ->
        shouldReturnTest(expected) {
            RequiredSerialName(Config.empty).findLintLinesInFile(code, filename = "Models.kt")
        }
    }
})
