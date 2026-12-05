package io.github.nakulov.standards.task.done

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class DoneFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "done: ${case.arg1}" },
        case(
            arg1 = "не ветка задачи",
            arg2 = makeDevDoneFacts(),
            arg3 = makeDoneRefusal(DONE_NOT_TASK_TEXT),
        ),
        case(
            arg1 = "правки в рабочей папке",
            arg2 = makeDirtyDoneFacts(),
            arg3 = makeDoneRefusal(DONE_DIRTY_TEXT),
        ),
        case(
            arg1 = "у ветки нет PR",
            arg2 = makeNoPullRequestDoneFacts(),
            arg3 = makeDoneRefusal(DONE_NO_PULL_REQUEST_TEXT),
        ),
        case(
            arg1 = "PR не слит",
            arg2 = makeNotMergedDoneFacts(),
            arg3 = makeDoneRefusal(DONE_NOT_MERGED_TEXT),
        ),
        case(
            arg1 = "из final, long-ветка открыта в другой папке",
            arg2 = makeLongOpenedDoneFacts(),
            arg3 = makeDoneRefusal(DONE_LONG_OPENED_TEXT),
        ),
        case(
            arg1 = "правки в рабочей папке и PR не слит: первым отказ о правках",
            arg2 = makeDirtyNotMergedDoneFacts(),
            arg3 = makeDoneRefusal(DONE_DIRTY_TEXT),
        ),
        case(
            arg1 = "правки в рабочей папке и нет PR: первым отказ о правках",
            arg2 = makeDirtyNoPullRequestDoneFacts(),
            arg3 = makeDoneRefusal(DONE_DIRTY_TEXT),
        ),
        case(
            arg1 = "из final, long-ветка открыта в другой папке и PR не слит: первым отказ о PR",
            arg2 = makeLongOpenedNotMergedDoneFacts(),
            arg3 = makeDoneRefusal(DONE_NOT_MERGED_TEXT),
        ),
        case(
            arg1 = "открытая задача уже в Done: статус остаётся",
            arg2 = makeOpenDoneStatusDoneFacts(),
            arg3 = makeOpenDoneStatusDoneDecision(),
        ),
        case(
            arg1 = "последний PR слит в основной папке",
            arg2 = makeLastDoneFacts(),
            arg3 = makeLastDoneDecision(),
        ),
        case(
            arg1 = "PR с Part of слит в своей копии",
            arg2 = makePartOfCopyDoneFacts(),
            arg3 = makePartOfCopyDoneDecision(),
        ),
        case(
            arg1 = "задача уже в Done",
            arg2 = makeAlreadyDoneFacts(),
            arg3 = makeAlreadyDoneDecision(),
        ),
        case(
            arg1 = "ветка блока слита в копии long-ветки",
            arg2 = makeBlockCopyDoneFacts(),
            arg3 = makeBlockCopyDoneDecision(),
        ),
        case(
            arg1 = "итоговый PR из final слит в копии long-ветки",
            arg2 = makeFinalCopyDoneFacts(),
            arg3 = makeFinalCopyDoneDecision(),
        ),
        case(
            arg1 = "из final, long-ветка только в origin",
            arg2 = makeRemoteLongDoneFacts(),
            arg3 = makeRemoteLongDoneDecision(),
        ),
        case(
            arg1 = "из final, long-ветка только локально",
            arg2 = makeLocalLongDoneFacts(),
            arg3 = makeLocalLongDoneDecision(),
        ),
        case(
            arg1 = "итоговый PR из final слит, long-ветки уже нет",
            arg2 = makeFinalNoLongDoneFacts(),
            arg3 = makeFinalNoLongDoneDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideDone()
        }
    }
})
