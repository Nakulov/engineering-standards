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

const val BODY_HANDLER_TEXT = "## Проблема\nТекст.\n"

fun makeHandlerBodyEdit(): GitHubAction.EditIssueBody {
    return GitHubAction.EditIssueBody(issue = ISSUE, body = BODY_HANDLER_TEXT)
}

const val BRANCH_HANDLER_SHA = "aa218f56b14c9653891f9e74264a383fa43fefbd"
const val BRANCH_HANDLER_REF_TEXT = "{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"$BRANCH_HANDLER_SHA\"," +
    "\"type\":\"commit\"}}"

fun makeHandlerDevCreate(): GitHubAction.CreateBranch {
    return GitHubAction.CreateBranch(
        name = "dev",
        from = "main",
        isDestructive = true,
    )
}

fun makeMainRefArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/git/ref/heads/main")
}

fun makeDevRefCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/git/refs",
        "-f",
        "ref=refs/heads/dev",
        "-f",
        "sha=$BRANCH_HANDLER_SHA",
    )
}

fun makeHandlerDevDefault(): GitHubAction.SetDefaultBranch {
    return GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true)
}

fun makeDevDefaultArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "PATCH",
        "repos/{owner}/{repo}",
        "-f",
        "default_branch=dev",
    )
}

fun makeHandlerMainDelete(): GitHubAction.DeleteBranch {
    return GitHubAction.DeleteBranch(name = "main")
}

fun makeMainDeleteArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "DELETE",
        "repos/{owner}/{repo}/git/refs/heads/main",
    )
}

const val CREATED_ISSUE = 40
const val CREATED_DATABASE_ID = "9040"
const val CREATED_NODE_ID = "I_40"
const val CREATED_TITLE = "Новая задача"
const val CREATED_BODY = "## Проблема\n"
const val CREATED_LABEL = "type:task"
const val CREATED_PARENT = 14
const val CREATED_BLOCKER = 13
const val CREATED_RESULT = "#40 создана → Backlog"
const val BACKLOG = "Backlog"
const val NO_BOARD_REFUSAL = "у репозитория нет связанной доски — свяжите с репозиторием одну доску"
const val NOT_IN_BACKLOG_MESSAGE = "#40 создана, но не в Backlog: у репозитория нет связанной доски — свяжите с " +
    "репозиторием одну доску; поставьте на доску вручную, команду не повторяйте"

fun makeHandlerTaskCreate(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = CREATED_LABEL,
        title = CREATED_TITLE,
        body = CREATED_BODY,
        blockedBy = emptyList(),
    )
}

fun makeHandlerSubtaskCreate(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = CREATED_LABEL,
        title = CREATED_TITLE,
        body = CREATED_BODY,
        blockedBy = listOf(element = CREATED_BLOCKER),
        parent = CREATED_PARENT,
    )
}

fun makeCreatedBacklogItem(): BoardItem {
    return makeCreatedItem(status = BACKLOG)
}

fun makeCreatedGroomedItem(): BoardItem {
    return makeCreatedItem(status = "Groomed")
}

private fun makeCreatedItem(status: String): BoardItem {
    return BoardItem(
        id = "PVTI_40",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = status,
        options = mapOf(BACKLOG to "p0"),
    )
}

const val STAGE_HANDLER_TITLE = "Этап 1"
const val STAGE_HANDLER_DESCRIPTION = "## Цель\nПилот."
const val STAGE_HANDLER_DUE = "2026-12-01"
const val STAGE_HANDLER_URL = "https://github.com/o/r/milestone/1"
const val STAGE_HANDLER_RESPONSE = """{"number":1,"html_url":"https://github.com/o/r/milestone/1"}"""

fun makeHandlerStageCreate(): GitHubAction.CreateStage {
    return GitHubAction.CreateStage(
        title = STAGE_HANDLER_TITLE,
        description = STAGE_HANDLER_DESCRIPTION,
        due = null,
    )
}

fun makeHandlerStageCreateWithDue(): GitHubAction.CreateStage {
    return GitHubAction.CreateStage(
        title = STAGE_HANDLER_TITLE,
        description = STAGE_HANDLER_DESCRIPTION,
        due = STAGE_HANDLER_DUE,
    )
}

fun makeStageCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/milestones",
        "-f",
        "title=$STAGE_HANDLER_TITLE",
        "-f",
        "description=$STAGE_HANDLER_DESCRIPTION",
    )
}

fun makeStageCreateWithDueArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/milestones",
        "-f",
        "title=$STAGE_HANDLER_TITLE",
        "-f",
        "description=$STAGE_HANDLER_DESCRIPTION",
        "-f",
        "due_on=${STAGE_HANDLER_DUE}T00:00:00Z",
    )
}
