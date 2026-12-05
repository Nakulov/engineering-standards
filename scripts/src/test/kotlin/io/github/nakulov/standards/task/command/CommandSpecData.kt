package io.github.nakulov.standards.task.command

import io.github.nakulov.standards.task.board.BoardItem
import io.github.nakulov.standards.task.github.IssueInfo

fun makeTaskInfo(): IssueInfo {
    return IssueInfo(number = 13, open = true, type = "type:task", openBlockers = emptyList())
}

fun makeClosedInfo(): IssueInfo {
    return IssueInfo(number = 13, open = false, type = "type:task", openBlockers = emptyList())
}

fun makeGroomedItem(): BoardItem {
    return makeItem(status = "Groomed")
}

fun makeInProgressItem(): BoardItem {
    return makeItem(status = "In progress")
}

fun makeBacklogItem(): BoardItem {
    return makeItem(status = "Backlog")
}

fun makeDoneItem(): BoardItem {
    return makeItem(status = "Done")
}

const val DIRTY_MESSAGE = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"

private fun makeItem(status: String): BoardItem {
    return BoardItem(
        id = "PVTI_13",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = status,
        options = mapOf("Groomed" to "g1", "In progress" to "p1", "Done" to "d1"),
    )
}
