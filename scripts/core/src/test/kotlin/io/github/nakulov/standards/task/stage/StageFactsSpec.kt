package io.github.nakulov.standards.task.stage

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StageFactsSpec : BehaviorSpec({
    val request = makeStageRequest()

    withGivens(
        nameFn = { case -> "решение: ${case.arg1}" },
        case(
            arg1 = "нет шаблона",
            arg2 = StageFacts(),
            arg3 = makeStageNoTemplateRefusal(),
        ),
        case(
            arg1 = "нет файла описания",
            arg2 = makeStageTemplateOnlyFacts(),
            arg3 = makeStageNoBodyRefusal(),
        ),
        case(
            arg1 = "пуст один раздел",
            arg2 = makeStagePartialFacts(),
            arg3 = makeStageOneEmptyRefusal(),
        ),
        case(
            arg1 = "пусты все разделы",
            arg2 = makeStageBlankFacts(),
            arg3 = makeStageAllEmptyRefusal(),
        ),
        case(
            arg1 = "всё заполнено — веха со сроком",
            arg2 = makeStageFilledFacts(),
            arg3 = makeStageCreateProceed(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideStage(request)
        }
    }

    shouldReturnTest(expected = makeStageCreateWithoutDueProceed(), options = TestOptions(name = "срока нет")) {
        makeStageFilledFacts().decideStage(makeStageRequestWithoutDue())
    }
})
