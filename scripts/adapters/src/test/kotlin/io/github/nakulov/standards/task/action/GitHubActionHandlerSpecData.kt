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

fun makeHandlerBoardLink(): GitHubAction.BoardAction.LinkBoard {
    return GitHubAction.BoardAction.LinkBoard(
        boardId = "PVT_7",
        url = "https://github.com/users/owner/projects/7",
        repositoryId = "R_1",
    )
}
