package io.github.nakulov.standards.task.start

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StartBranchDecisionSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "ветка здесь: ${case.arg1}" },
        case(
            arg1 = "открыта в другой папке",
            arg2 = makeOpenedElsewhereFacts(),
            arg3 = makeStartRefusal(START_OPENED_TEXT),
        ),
        case(
            arg1 = "разошлась с origin",
            arg2 = makeDivergedFacts(),
            arg3 = makeStartRefusal(START_DIVERGED_TEXT),
        ),
        case(
            arg1 = "ветки нет",
            arg2 = makeAbsentFacts(),
            arg3 = makeAbsentBranchDecision(),
        ),
        case(
            arg1 = "отстала от origin",
            arg2 = makeBehindFacts(),
            arg3 = makeBehindBranchDecision(),
        ),
        case(
            arg1 = "только в origin",
            arg2 = makeRemoteOnlyFacts(),
            arg3 = makeSwitchBranchDecision(),
        ),
        case(
            arg1 = "уже открыта здесь",
            arg2 = makeOpenedMainFacts(),
            arg3 = makeSwitchBranchDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            StartBranchDecision.decideHere(facts, makeHereStartRequest())
        }
    }

    shouldReturnTest(expected = makeLongBranchDecision(), options = TestOptions(name = "новая long-ветка — в origin")) {
        StartBranchDecision.decideHere(makeAbsentLongFacts(), makeLongStartRequest())
    }

    withGivens(
        nameFn = { case -> "ветка от long-ветки: ${case.arg1}" },
        case(
            arg1 = "long-ветка в origin",
            arg2 = makePushedFromFacts(),
            arg3 = makeFromBranchDecision(),
        ),
        case(
            arg1 = "long-ветки нет в origin",
            arg2 = makeMissingFromFacts(),
            arg3 = makeStartRefusal(START_NO_FROM_TEXT),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            StartBranchDecision.decideHere(facts, makeFromStartRequest())
        }
    }

    withGivens(
        nameFn = { case -> "ветка в копии: ${case.arg1}" },
        case(
            arg1 = "открыта в своей копии, отстала",
            arg2 = makeOpenedCopyFacts(),
            arg3 = makeOwnStartCopy(),
            arg4 = makeOpenedCopyDecision(),
        ),
        case(
            arg1 = "открыта в своей копии, не отстала",
            arg2 = makeOpenedSameCopyFacts(),
            arg3 = makeOwnStartCopy(),
            arg4 = makeOpenedSameCopyDecision(),
        ),
        case(
            arg1 = "открыта в основной папке",
            arg2 = makeOpenedMainCopyFacts(),
            arg3 = makeAbsentStartCopy(),
            arg4 = makeStartRefusal(START_OPENED_MAIN_TEXT),
        ),
        case(
            arg1 = "разошлась с origin",
            arg2 = makeDivergedCopyFacts(),
            arg3 = makeAbsentStartCopy(),
            arg4 = makeStartRefusal(START_DIVERGED_TEXT),
        ),
        case(
            arg1 = "ветка есть, копии нет",
            arg2 = makeRemoteOnlyCopyFacts(),
            arg3 = makeAbsentStartCopy(),
            arg4 = makeAddCopyDecision(),
        ),
        case(
            arg1 = "своя чистая копия, ветка отстала",
            arg2 = makeBehindOwnCopyFacts(),
            arg3 = makeOwnStartCopy(),
            arg4 = makeSwitchCopyDecision(),
        ),
        case(
            arg1 = "ветка есть, папка — не копия",
            arg2 = makeForeignCopyFacts(),
            arg3 = makeForeignStartCopy(),
            arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
        ),
        case(
            arg1 = "ветка есть, в копии правки",
            arg2 = makeChangedCopyFacts(),
            arg3 = makeChangedStartCopy(),
            arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
        ),
        case(
            arg1 = "ветки нет, папка занята",
            arg2 = makeOccupiedNewCopyFacts(),
            arg3 = makeForeignStartCopy(),
            arg4 = makeStartRefusal(START_OCCUPIED_TEXT),
        ),
        case(
            arg1 = "ветки нет",
            arg2 = makeNewCopyFacts(),
            arg3 = makeAbsentStartCopy(),
            arg4 = makeNewCopyDecision(),
        ),
        case(
            arg1 = "ветки нет, файлов .worktreeinclude нет",
            arg2 = makeNewEmptyCopyFacts(),
            arg3 = makeAbsentStartCopy(),
            arg4 = makeNewEmptyCopyDecision(),
        ),
    ) { name, facts, copy, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            StartBranchDecision.decideCopy(facts, makeCopyStartRequest(), copy)
        }
    }

    withGivens(
        nameFn = { case -> "ветка в копии с ключом: ${case.arg1}" },
        case(
            arg1 = "--long, ветки нет",
            arg2 = makeNewLongCopyFacts(),
            arg3 = makeLongCopyStartRequest(),
            arg4 = makeNewLongCopyDecision(),
        ),
        case(
            arg1 = "--from, ветки нет, long-ветка есть",
            arg2 = makePushedFromCopyFacts(),
            arg3 = makeFromCopyStartRequest(),
            arg4 = makeFromCopyDecision(),
        ),
        case(
            arg1 = "--from, ветки нет, long-ветки нет",
            arg2 = makeMissingFromCopyFacts(),
            arg3 = makeFromCopyStartRequest(),
            arg4 = makeStartRefusal(START_NO_FROM_TEXT),
        ),
        case(
            arg1 = "--from, ветка есть, long-ветки нет",
            arg2 = makeExistingFromCopyFacts(),
            arg3 = makeFromCopyStartRequest(),
            arg4 = makeExistingFromCopyDecision(),
        ),
    ) { name, facts, request, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            StartBranchDecision.decideCopy(facts, request, makeAbsentStartCopy())
        }
    }
})
