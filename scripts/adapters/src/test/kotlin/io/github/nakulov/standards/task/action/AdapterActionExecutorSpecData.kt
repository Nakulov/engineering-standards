package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError

const val NEXT_ISSUE = 164
const val MOVED_REPORT = "#186 → In progress"
const val NEXT_MOVED_REPORT = "#164 → Done"
const val MOVE_DESCRIPTION = "перевести #186 в «In progress»"
const val NEXT_MOVE_DESCRIPTION = "перевести #164 в «Done»"
const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"
const val UNKNOWN_AREA_MESSAGE = "нет обработчика действия «удалить всё» — область без обработчика в " +
    "AdapterActionExecutor"
const val UNKNOWN_DESCRIPTION = "удалить всё"

fun makeMove(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS)
}

fun makeNextMove(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = NEXT_ISSUE, status = Status.DONE)
}

fun makeTwoMoves(): List<Action> {
    return listOf(makeMove(), makeNextMove())
}

fun makeMoveFailure(): TaskError.Failure {
    return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
}
