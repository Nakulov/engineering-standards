package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status

const val REFUSED_TEXT = "#164 закрыта — откройте задачу или возьмите другую"
const val NOTE = "#164 уже в «In progress» — статус остаётся"
const val DECISION_ISSUE = 164
const val NEXT_DECISION_ISSUE = 186
const val MOVED_REPORT = "#164 → In progress"
const val NEXT_MOVED_REPORT = "#186 → Done"
const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"
const val DECISION_RESULT = "https://github.com/owner/repo/pull/318"

fun makeRefused(): Decision {
    return Decision.Refused(text = REFUSED_TEXT)
}

fun makeProceedWithNote(): Decision {
    return Decision.Proceed(actions = makeActions(), notes = listOf(NOTE))
}

fun makeProceed(): Decision {
    return Decision.Proceed(actions = makeActions())
}

fun makeMove(): Action {
    return GitHubAction.MoveCard(issue = DECISION_ISSUE, status = Status.IN_PROGRESS)
}

fun makeNextMove(): Action {
    return GitHubAction.MoveCard(issue = NEXT_DECISION_ISSUE, status = Status.DONE)
}

fun makeMoveFailure(): TaskError.Failure {
    return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
}

private fun makeActions(): List<Action> {
    return listOf(makeMove(), makeNextMove())
}
