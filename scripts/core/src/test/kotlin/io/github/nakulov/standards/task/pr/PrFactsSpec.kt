package io.github.nakulov.standards.task.pr

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class PrFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "pr: ${case.arg1}" },
        case(
            arg1 = "не ветка задачи",
            arg2 = makeDevPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_NOT_TASK_TEXT),
        ),
        case(
            arg1 = "long-ветка",
            arg2 = makeLongPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_LONG_TEXT),
        ),
        case(
            arg1 = "--ready не из ветки задачи",
            arg2 = makeDevPrFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makePrRefusal(PR_NOT_TASK_TEXT),
        ),
        case(
            arg1 = "--ready из long-ветки",
            arg2 = makeLongPrFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makePrRefusal(PR_LONG_TEXT),
        ),
        case(
            arg1 = "правки в рабочей папке",
            arg2 = makeDirtyPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_DIRTY_TEXT),
        ),
        case(
            arg1 = "нет файла PR",
            arg2 = makeNoBodyPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_NO_BODY_TEXT),
        ),
        case(
            arg1 = "PR ветки уже слит: отказ до отправки",
            arg2 = makeMergedPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_MERGED_TEXT),
        ),
        case(
            arg1 = "правки и PR слит: первым отказ о правках",
            arg2 = makeDirtyMergedPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_DIRTY_TEXT),
        ),
        case(
            arg1 = "текст PR без строки «Автоматически»",
            arg2 = makeNoAutomaticPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makePrRefusal(PR_NO_AUTOMATIC_REFUSAL),
        ),
        case(
            arg1 = "первый PR в dev: план убран, проверка, отправка, черновик",
            arg2 = makeFirstPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makeFirstPrDecision(),
        ),
        case(
            arg1 = "повтор в dev при открытом PR: план убран, проверка, отправка, PR обновлён с Closes",
            arg2 = makeRepeatPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makeRepeatPrDecision(),
        ),
        case(
            arg1 = "повтор с --part: PR обновлён",
            arg2 = makePartPrFacts(),
            arg3 = makePartPrRequest(),
            arg4 = makePartPrDecision(),
        ),
        case(
            arg1 = "ветка от long-ветки: PR в неё с Part of",
            arg2 = makeBlockPrFacts(),
            arg3 = makePrPublishRequest(),
            arg4 = makeBlockPrDecision(),
        ),
        case(
            arg1 = "--ready без PR",
            arg2 = makeReadyNoPullRequestFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makePrRefusal(PR_NO_PULL_REQUEST_TEXT),
        ),
        case(
            arg1 = "--ready, PR слит",
            arg2 = makeReadyMergedFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makePrRefusal(PR_MERGED_TEXT),
        ),
        case(
            arg1 = "--ready, PR закрывает задачу: в ревью и In review",
            arg2 = makeReadyClosingFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makeReadyClosingDecision(),
        ),
        case(
            arg1 = "--ready, PR Part of: статус остаётся",
            arg2 = makeReadyPartOfFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makeReadyPartOfDecision(),
        ),
        case(
            arg1 = "--ready с правками в папке: правки не мешают",
            arg2 = makeReadyDirtyFacts(),
            arg3 = makeReadyPrRequest(),
            arg4 = makeReadyClosingDecision(),
        ),
    ) { name, facts, request, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decidePr(request)
        }
    }
})
