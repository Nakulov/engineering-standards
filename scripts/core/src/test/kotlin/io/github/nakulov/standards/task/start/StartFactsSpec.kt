package io.github.nakulov.standards.task.start

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StartFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "start: ${case.arg1}" },
        case(
            arg1 = "правки в рабочей папке",
            arg2 = makeDirtyStartFacts(),
            arg3 = makeStartRefusal(START_DIRTY_TEXT),
        ),
        case(
            arg1 = "правки и задача закрыта",
            arg2 = makeDirtyClosedStartFacts(),
            arg3 = makeStartRefusal(START_DIRTY_TEXT),
        ),
        case(
            arg1 = "задача закрыта",
            arg2 = makeClosedStartFacts(),
            arg3 = makeStartRefusal(START_CLOSED_TEXT),
        ),
        case(
            arg1 = "эпик",
            arg2 = makeEpicStartFacts(),
            arg3 = makeStartRefusal(START_EPIC_TEXT),
        ),
        case(
            arg1 = "задача в Backlog",
            arg2 = makeBacklogStartFacts(),
            arg3 = makeStartRefusal(START_BACKLOG_TEXT),
        ),
        case(
            arg1 = "открыты блокеры",
            arg2 = makeBlockedStartFacts(),
            arg3 = makeStartRefusal(START_BLOCKED_TEXT),
        ),
        case(
            arg1 = "исследование",
            arg2 = makeResearchStartFacts(),
            arg3 = makeResearchStartDecision(),
        ),
        case(
            arg1 = "ветки нет, задача в Groomed",
            arg2 = makeNewStartFacts(),
            arg3 = makeNewStartDecision(),
        ),
        case(
            arg1 = "ветки нет, задача уже In progress",
            arg2 = makeInProgressStartFacts(),
            arg3 = makeInProgressStartDecision(),
        ),
        case(
            arg1 = "ветки нет, задача In review",
            arg2 = makeReviewStartFacts(),
            arg3 = makeStartRefusal(START_REVIEW_TEXT),
        ),
        case(
            arg1 = "ветка в origin, задача In review",
            arg2 = makeReviewFixStartFacts(),
            arg3 = makeReviewFixStartDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideStart(makeHereStartRequest())
        }
    }

    withGivens(
        nameFn = { case -> "start --worktree: ${case.arg1}" },
        case(
            arg1 = "исследование",
            arg2 = makeCopyResearchStartFacts(),
            arg3 = makeStartRefusal(START_RESEARCH_COPY_TEXT),
        ),
        case(
            arg1 = "правки в основной папке",
            arg2 = makeDirtyCopyStartFacts(),
            arg3 = makeDirtyCopyStartDecision(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideStart(makeCopyStartRequest())
        }
    }

    withGivens(
        nameFn = { case -> "start --with-changes: ${case.arg1}" },
        case(
            arg1 = "правки в рабочей папке",
            arg2 = makeDirtyStartFacts(),
            arg3 = makeCarryStartRequest(),
            arg4 = makeNewStartDecision(),
        ),
        case(
            arg1 = "чистая папка",
            arg2 = makeNewStartFacts(),
            arg3 = makeCarryStartRequest(),
            arg4 = makeNewStartDecision(),
        ),
        case(
            arg1 = "ветка уже есть",
            arg2 = makeDirtyExistingStartFacts(),
            arg3 = makeCarryStartRequest(),
            arg4 = makeStartRefusal(START_CARRY_EXISTING_TEXT),
        ),
        case(
            arg1 = "исследование, правки в рабочей папке",
            arg2 = makeDirtyResearchStartFacts(),
            arg3 = makeCarryStartRequest(),
            arg4 = makeResearchStartDecision(),
        ),
        case(
            arg1 = "с --worktree",
            arg2 = makeDirtyCopyStartFacts(),
            arg3 = makeCopyCarryStartRequest(),
            arg4 = makeStartRefusal(START_CARRY_COPY_TEXT),
        ),
    ) { name, facts, request, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideStart(request)
        }
    }
})
