package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class FinalFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "final: ${case.arg1}" },
        case(
            arg1 = "запуск из dev",
            arg2 = makeDevFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_DEV),
        ),
        case(
            arg1 = "отсоединённый HEAD",
            arg2 = makeOtherBranchFinalFacts(branch = ""),
            arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_DETACHED),
        ),
        case(
            arg1 = "long-ветка другой задачи",
            arg2 = makeOtherBranchFinalFacts(branch = "long/14-other"),
            arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_OTHER_LONG),
        ),
        case(
            arg1 = "ветка задачи, но не final",
            arg2 = makeOtherBranchFinalFacts(branch = "task/13-big"),
            arg3 = makeFinalRefusal(FINAL_WRONG_BRANCH_TASK),
        ),
        case(
            arg1 = "правки в рабочей папке",
            arg2 = makeDirtyFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_DIRTY_TEXT),
        ),
        case(
            arg1 = "из final нет long-ветки",
            arg2 = makeNoLongFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_NO_LONG_TEXT),
        ),
        case(
            arg1 = "PR итоговой ветки уже слит: отказ до действий",
            arg2 = makeMergedFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_MERGED_TEXT),
        ),
        case(
            arg1 = "нет файла PR",
            arg2 = makeNoBodyFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_NO_BODY_TEXT),
        ),
        case(
            arg1 = "текст PR без строки «Автоматически»",
            arg2 = makeNoAutomaticFinalFacts(),
            arg3 = makeFinalRefusal(FINAL_NO_AUTOMATIC_REFUSAL),
        ),
        case(
            arg1 = "первый запуск из long: ветка, план, проверка, отправка, PR не черновик, In review",
            arg2 = makeFirstFinalFacts(),
            arg3 = makeFirstFinalDecision(),
        ),
        case(
            arg1 = "повтор из final: слияние, PR обновлён",
            arg2 = makeRepeatFinalFacts(),
            arg3 = makeRepeatFinalDecision(),
        ),
        case(
            arg1 = "повтор из long, final локальная: переключение и слияние",
            arg2 = makeLocalSwitchFinalFacts(),
            arg3 = makeLocalSwitchFinalDecision(),
        ),
        case(
            arg1 = "повтор из long, final только в origin: переключение и слияние",
            arg2 = makeRemoteSwitchFinalFacts(),
            arg3 = makeRemoteSwitchFinalDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideFinal(makeFinalRequest())
        }
    }
})
