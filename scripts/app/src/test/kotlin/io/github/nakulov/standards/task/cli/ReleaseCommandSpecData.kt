package io.github.nakulov.standards.task.cli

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
