package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.board.BoardItem

const val ISSUE = 186
const val NODE_ID = "I_186"
const val IN_PROGRESS = "In progress"

fun makeMoveToInProgress(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = ISSUE, status = Status.IN_PROGRESS)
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
