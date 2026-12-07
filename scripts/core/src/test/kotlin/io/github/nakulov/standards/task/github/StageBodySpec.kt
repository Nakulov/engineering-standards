package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StageBodySpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "описание этапа: ${case.arg1}" },
        case(
            arg1 = "всё заполнено",
            arg2 = STAGE_FULL,
            arg3 = emptyList<String>(),
        ),
        case(
            arg1 = "часть разделов пуста или не написана",
            arg2 = STAGE_PARTIAL,
            arg3 = makeStagePartialEmpty(),
        ),
        case(
            arg1 = "текста нет",
            arg2 = "",
            arg3 = makeStageAllSections(),
        ),
    ) { name, text, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            StageBody.emptySections(template = STAGE_TEMPLATE, text = text)
        }
    }
})
