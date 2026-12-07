package io.github.nakulov.standards.lifecycle

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class TaskLifecycleSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "groomed из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.GROOMED), arg2 = Status.BACKLOG),
        case(arg1 = makeNote(text = "#163 уже в «Groomed»"), arg2 = Status.GROOMED),
        case(arg1 = makeNote(text = "#163 уже в «In progress»"), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeNote(text = "#163 уже в «In review»"), arg2 = Status.IN_REVIEW),
        case(arg1 = makeNote(text = "#163 уже в «Done»"), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnGroomed(TASK_NUMBER, status)
        }
    }

    withGivens(
        nameFn = { case -> "start из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.IN_PROGRESS), arg2 = Status.GROOMED),
        case(arg1 = makeNote(text = "#163 уже In progress"), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeRefusal(text = "#163 в статусе «Backlog» — сначала груминг"), arg2 = Status.BACKLOG),
        case(arg1 = makeRefusal(text = "#163 в статусе «In review» — сначала груминг"), arg2 = Status.IN_REVIEW),
        case(arg1 = makeRefusal(text = "#163 в статусе «Done» — сначала груминг"), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnStart(
                TASK_NUMBER,
                status,
                hasBranch = false,
            )
        }
    }

    withGivens(
        nameFn = { case -> "start с веткой из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.IN_PROGRESS), arg2 = Status.GROOMED),
        case(arg1 = makeNote(text = "#163 уже In progress"), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeNote(text = "#163 уже In review"), arg2 = Status.IN_REVIEW),
        case(arg1 = makeRefusal(text = "#163 в статусе «Backlog» — сначала груминг"), arg2 = Status.BACKLOG),
        case(arg1 = makeRefusal(text = "#163 в статусе «Done» — сначала груминг"), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnStart(
                TASK_NUMBER,
                status,
                hasBranch = true,
            )
        }
    }

    withGivens(
        nameFn = { case -> "pr --ready из ${case.arg2.title}, последний PR: ${case.arg3}" },
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.IN_PROGRESS,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.BACKLOG,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.IN_REVIEW),
            arg2 = Status.DONE,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 — PR не последний (Part of), статус остаётся"),
            arg2 = Status.IN_PROGRESS,
            arg3 = false,
        ),
    ) { expected, status, isLastPart ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnPullRequestReady(
                TASK_NUMBER,
                status,
                isLastPart,
            )
        }
    }

    withGivens(
        nameFn = { case -> "final из ${case.arg2.title}" },
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.BACKLOG),
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.IN_PROGRESS),
        case(arg1 = makeMove(status = Status.IN_REVIEW), arg2 = Status.DONE),
    ) { expected, status ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnFinal(TASK_NUMBER, status)
        }
    }

    withGivens(
        nameFn = { case -> "done из ${case.arg2.title}, задача закрыта: ${case.arg3}" },
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.IN_REVIEW,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.BACKLOG,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.GROOMED,
            arg3 = true,
        ),
        case(
            arg1 = makeMove(status = Status.DONE),
            arg2 = Status.IN_PROGRESS,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 → Done"),
            arg2 = Status.DONE,
            arg3 = true,
        ),
        case(
            arg1 = makeNote(text = "#163 открыта — не последний PR задачи, статус остаётся"),
            arg2 = Status.IN_REVIEW,
            arg3 = false,
        ),
        case(
            arg1 = makeNote(text = "#163 открыта — не последний PR задачи, статус остаётся"),
            arg2 = Status.DONE,
            arg3 = false,
        ),
    ) { expected, status, isLastPart ->
        shouldReturnTest(expected) {
            TaskLifecycle.decideOnDone(
                TASK_NUMBER,
                status,
                isLastPart,
            )
        }
    }
})
