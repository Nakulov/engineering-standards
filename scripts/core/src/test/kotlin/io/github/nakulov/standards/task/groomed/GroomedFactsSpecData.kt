package io.github.nakulov.standards.task.groomed

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status

const val GROOMED_ISSUE = 205
const val GROOMED_CLOSED_TEXT = "#205 закрыта"
const val GROOMED_EPIC_TEXT = "#205 — эпик: в Groomed переводятся его подзадачи"
const val GROOMED_ALREADY_TEXT = "#205 уже в «Groomed»"

fun makeBacklogGroomedTask(): TaskFacts {
    return makeGroomedTask(
        isOpen = true,
        isEpic = false,
        status = Status.BACKLOG,
    )
}

fun makeBacklogGroomedFacts(): GroomedFacts {
    return GroomedFacts(task = makeBacklogGroomedTask())
}

fun makeAlreadyGroomedFacts(): GroomedFacts {
    val task = makeGroomedTask(
        isOpen = true,
        isEpic = false,
        status = Status.GROOMED,
    )
    return GroomedFacts(task = task)
}

fun makeClosedGroomedFacts(): GroomedFacts {
    val task = makeGroomedTask(
        isOpen = false,
        isEpic = false,
        status = Status.BACKLOG,
    )
    return GroomedFacts(task = task)
}

fun makeEpicGroomedFacts(): GroomedFacts {
    val task = makeGroomedTask(
        isOpen = true,
        isEpic = true,
        status = Status.BACKLOG,
    )
    return GroomedFacts(task = task)
}

fun makeGroomedRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

fun makeGroomedMove(): Decision {
    val move = GitHubAction.MoveCard(issue = GROOMED_ISSUE, status = Status.GROOMED)
    return Decision.Proceed(actions = listOf(element = move))
}

fun makeAlreadyGroomedNote(): Decision {
    return Decision.Proceed(actions = emptyList(), notes = listOf(element = GROOMED_ALREADY_TEXT))
}

private fun makeGroomedTask(
    isOpen: Boolean,
    isEpic: Boolean,
    status: Status,
): TaskFacts {
    return TaskFacts(
        number = GROOMED_ISSUE,
        isOpen = isOpen,
        isEpic = isEpic,
        isResearch = false,
        openBlockers = emptyList(),
        status = status,
    )
}
