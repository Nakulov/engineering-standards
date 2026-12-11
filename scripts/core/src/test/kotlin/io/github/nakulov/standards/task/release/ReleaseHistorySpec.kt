package io.github.nakulov.standards.task.release

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReleaseHistorySpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "черновик: ${case.arg1}" },
        case(
            arg1 = "после выпуска v1.1.0",
            arg2 = makeTaggedHistory(),
            arg3 = makeTaggedDraft(),
        ),
        case(
            arg1 = "выпусков не было",
            arg2 = makeFirstHistory(),
            arg3 = makeFirstDraft(),
        ),
        case(
            arg1 = "изменений нет",
            arg2 = makeEmptyHistory(),
            arg3 = makeNothingNewRefusal(),
        ),
        case(
            arg1 = "нет release.yml",
            arg2 = makeNoWorkflowHistory(),
            arg3 = makeNoWorkflowRefusal(),
        ),
        case(
            arg1 = "нет release.yml и изменений",
            arg2 = makeNoWorkflowEmptyHistory(),
            arg3 = makeNoWorkflowRefusal(),
        ),
        case(
            arg1 = "тег не по формату",
            arg2 = makeBadTagHistory(),
            arg3 = makeBadTagRefusal(),
        ),
    ) { _, history, expected ->
        shouldReturnTest(expected) {
            history.decideDraft()
        }
    }
})
