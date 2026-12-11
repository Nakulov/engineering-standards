package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.release.ReleaseCommit
import io.github.nakulov.standards.task.release.ReleaseHistory

const val RELEASE_COMMAND_COMMIT = "4f2a9c1e"
const val RELEASE_COMMAND_LAST = "прошлый выпуск: v1.1.0"
const val RELEASE_COMMAND_NEXT = "следующий: patch 1.1.1, minor 1.2.0, major 2.0.0"
const val RELEASE_COMMAND_CHANGE = "Опечатка в README (#409) — README.md"

fun makeCommandReleaseHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = RELEASE_COMMAND_COMMIT,
        commits = listOf(ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md"))),
        hasWorkflow = true,
        lastTag = "v1.1.0",
    )
}

fun makeDraftArgs(): List<String> {
    return listOf(element = "--draft")
}

fun makeNoReleaseArgs(): List<String> {
    return emptyList()
}

fun makeDraftWithVersionArgs(): List<String> {
    return listOf("--draft", "1.2.0")
}

const val RELEASE_COMMAND_NOTES_PATH = "/work/notes.md"
const val RELEASE_COMMAND_NOTES = "## Что сделать проекту\n\nНичего\n"
const val RELEASE_COMMAND_REPORT = "тег v1.2.0 отправлен — публикацию и Release делает workflow «Выпуск»"

fun makeReleaseArgs(): List<String> {
    return listOf(
        "1.2.0",
        "--notes-file",
        "notes.md",
    )
}

fun makeVersionOnlyArgs(): List<String> {
    return listOf(element = "1.2.0")
}

fun makeNotesOnlyArgs(): List<String> {
    return listOf("--notes-file", "notes.md")
}

fun makeCommandReleaseTag(): GitAction.PushReleaseTag {
    return GitAction.PushReleaseTag(
        tag = "v1.2.0",
        commit = RELEASE_COMMAND_COMMIT,
        notesFile = RELEASE_COMMAND_NOTES_PATH,
    )
}
