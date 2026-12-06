package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.GitHubAction

const val NEW_COMMAND_TYPE = "task"
const val NEW_COMMAND_TITLE_OPTION = "--title"
const val NEW_COMMAND_BODY_OPTION = "--body-file"
const val NEW_COMMAND_PARENT_OPTION = "--parent"
const val NEW_COMMAND_BLOCKED_OPTION = "--blocked-by"
const val NEW_COMMAND_LABEL = "type:task"
const val NEW_COMMAND_TITLE = "Новая задача"
const val NEW_COMMAND_BODY_PATH = "/work/body.md"
const val NEW_COMMAND_RELATIVE_BODY = "body.md"
const val NEW_COMMAND_BODY = "## Проблема\n"
const val NEW_COMMAND_TEMPLATE_PATH = ".github/ISSUE_TEMPLATE/task.md"
const val NEW_COMMAND_TEMPLATE = "---\nlabels: [$NEW_COMMAND_LABEL]\n---\n"
const val NEW_COMMAND_REPORT = "задача создана: $NEW_COMMAND_LABEL"
const val NEW_COMMAND_LINKED_REPORT = "задача создана: $NEW_COMMAND_LABEL, подзадача #14"
const val NEW_COMMAND_RESULT = "#40 создана → Backlog"
const val NEW_COMMAND_PARENT = 14
const val NEW_COMMAND_FIRST_BLOCKER = 13
const val NEW_COMMAND_SECOND_BLOCKER = 8

fun makeNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_TITLE_OPTION,
        NEW_COMMAND_TITLE,
        NEW_COMMAND_BODY_OPTION,
        NEW_COMMAND_BODY_PATH,
    )
}

// Связи с решёткой и без; файл тела от папки -C (COMMAND_DIRECTORY).
fun makeLinkedNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_TITLE_OPTION,
        NEW_COMMAND_TITLE,
        NEW_COMMAND_BODY_OPTION,
        NEW_COMMAND_RELATIVE_BODY,
        NEW_COMMAND_PARENT_OPTION,
        "#14",
        NEW_COMMAND_BLOCKED_OPTION,
        "#13, 8",
    )
}

fun makeNewCommandAction(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = NEW_COMMAND_LABEL,
        title = NEW_COMMAND_TITLE,
        body = NEW_COMMAND_BODY,
        blockedBy = emptyList(),
    )
}

fun makeLinkedNewCommandAction(): GitHubAction.CreateTask {
    return GitHubAction.CreateTask(
        label = NEW_COMMAND_LABEL,
        title = NEW_COMMAND_TITLE,
        body = NEW_COMMAND_BODY,
        blockedBy = listOf(NEW_COMMAND_FIRST_BLOCKER, NEW_COMMAND_SECOND_BLOCKER),
        parent = NEW_COMMAND_PARENT,
    )
}

fun makeNoNewCommandArgs(): List<String> {
    return emptyList()
}

fun makeUntitledNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_BODY_OPTION,
        NEW_COMMAND_BODY_PATH,
    )
}

fun makeNoBodyNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_TITLE_OPTION,
        NEW_COMMAND_TITLE,
    )
}

fun makeWordParentNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_TITLE_OPTION,
        NEW_COMMAND_TITLE,
        NEW_COMMAND_BODY_OPTION,
        NEW_COMMAND_BODY_PATH,
        NEW_COMMAND_PARENT_OPTION,
        "abc",
    )
}

fun makeWordBlockerNewCommandArgs(): List<String> {
    return listOf(
        NEW_COMMAND_TYPE,
        NEW_COMMAND_TITLE_OPTION,
        NEW_COMMAND_TITLE,
        NEW_COMMAND_BODY_OPTION,
        NEW_COMMAND_BODY_PATH,
        NEW_COMMAND_BLOCKED_OPTION,
        "13,x",
    )
}
