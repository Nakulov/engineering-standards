package io.github.nakulov.standards.detekt

import dev.detekt.api.Config
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReifiedSerializerSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> case.arg2 },
        case(arg1 = makeGeneratedSerializerFindings(), arg2 = GENERATED_SERIALIZER_CODE),
        case(arg1 = makeGenericSerializerFindings(), arg2 = GENERIC_SERIALIZER_CODE),
        case(arg1 = makeJsonElementSerializerFindings(), arg2 = JSON_ELEMENT_SERIALIZER_CODE),
        case(arg1 = makeBuiltinSerializerFindings(), arg2 = BUILTIN_SERIALIZER_CODE),
        case(arg1 = makeQualifiedSerializerFindings(), arg2 = QUALIFIED_SERIALIZER_CODE),
        case(arg1 = emptyList(), arg2 = REIFIED_SERIALIZER_CODE),
        case(arg1 = emptyList(), arg2 = MODULE_SERIALIZER_CODE),
        case(arg1 = emptyList(), arg2 = LIST_SERIALIZER_CODE),
    ) { expected, code ->
        shouldReturnTest(expected) { ReifiedSerializer(Config.empty).findLintLinesInFile(code, filename = "Sample.kt") }
    }
})
