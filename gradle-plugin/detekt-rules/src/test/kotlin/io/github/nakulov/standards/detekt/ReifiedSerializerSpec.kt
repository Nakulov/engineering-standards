package io.github.nakulov.standards.detekt

import dev.detekt.api.Config
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReifiedSerializerSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "вызов: ${case.arg2}" },
        case(
            arg1 = makeGeneratedSerializerFindings(),
            arg2 = "сгенерированный X.serializer()",
            arg3 = GENERATED_SERIALIZER_CODE,
        ),
        case(
            arg1 = makeGenericSerializerFindings(),
            arg2 = "сгенерированный serializer с аргументом-сериализатором",
            arg3 = GENERIC_SERIALIZER_CODE,
        ),
        case(
            arg1 = makeJsonElementSerializerFindings(),
            arg2 = "JsonElement.serializer()",
            arg3 = JSON_ELEMENT_SERIALIZER_CODE,
        ),
        case(
            arg1 = makeBuiltinSerializerFindings(),
            arg2 = "String.serializer() во встроенном сериализаторе",
            arg3 = BUILTIN_SERIALIZER_CODE,
        ),
        case(
            arg1 = makeQualifiedSerializerFindings(),
            arg2 = "составной получатель с классом в конце",
            arg3 = QUALIFIED_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "serializer<T>()",
            arg3 = REIFIED_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "serializer(type) у модуля",
            arg3 = MODULE_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "serializer<T>() во встроенном сериализаторе",
            arg3 = LIST_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "заглавный получатель с аргументом типа",
            arg3 = TYPED_CLASS_SERIALIZER_CODE,
        ),
        case(
            arg1 = emptyList(),
            arg2 = "составной получатель со строчным концом",
            arg3 = LOWERCASE_QUALIFIED_SERIALIZER_CODE,
        ),
    ) { expected, _, code ->
        shouldReturnTest(expected) { ReifiedSerializer(Config.empty).findLintLinesInFile(code, filename = "Sample.kt") }
    }
})
