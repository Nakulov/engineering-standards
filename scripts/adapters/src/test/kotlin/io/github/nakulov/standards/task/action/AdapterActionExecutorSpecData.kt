package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.board.BoardItem
import io.github.nakulov.standards.task.cli.TaskError

const val ISSUE = 186
const val NEXT_ISSUE = 164
const val NODE_ID = "I_186"
const val NEXT_NODE_ID = "I_164"
const val IN_PROGRESS = "In progress"
const val DONE = "Done"
const val MOVED_REPORT = "#186 → In progress"
const val MOVE_DESCRIPTION = "перевести #186 в «In progress»"
const val NEXT_MOVE_DESCRIPTION = "перевести #164 в «Done»"
const val MOVE_FAILURE_MESSAGE = "на доске нет статуса «Done» — статусы по стандарту: Backlog, Groomed"

fun makeMoveToInProgress(): List<Action> {
    return listOf(Action.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS))
}

fun makeTwoMoves(): List<Action> {
    return listOf(
        Action.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS),
        Action.MoveCard(issue = NEXT_ISSUE, status = Status.DONE),
    )
}

fun makeItem(): BoardItem {
    return BoardItem(
        id = "PVTI_186",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = "Groomed",
        options = mapOf("In progress" to "p1"),
    )
}

fun makeNextItem(): BoardItem {
    return BoardItem(
        id = "PVTI_164",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = "In review",
        options = emptyMap(),
    )
}

fun makeMoveFailure(): TaskError.Failure {
    return TaskError.Failure(message = MOVE_FAILURE_MESSAGE)
}
