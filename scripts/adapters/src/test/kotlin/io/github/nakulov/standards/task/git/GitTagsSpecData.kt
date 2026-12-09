package io.github.nakulov.standards.task.git

import io.github.nakulov.standards.task.release.ReleaseCommit
import io.github.nakulov.standards.task.release.ReleaseHistory

const val TAGS_REF = "origin/dev"
const val TAGS_LAST = "v1.2.0"
const val TAGS_COMMIT = "4f2a9c1e"

// Вывод git log --format=%x1e%s --name-only: запись начинается с U+001E, затем заголовок, пустая строка, файлы.
const val TAGS_LOG = "\u001eКоманда task release (#410)\n\nscripts/app/Release.kt\ndocs/commands/release.md\n" +
    "\u001eОпечатка в README (#409)\n\nREADME.md"

fun makeFetchTagsArgs(): List<String> {
    return listOf(
        "fetch",
        "--quiet",
        "--tags",
        "origin",
    )
}

fun makeMergedTagsArgs(): List<String> {
    return listOf(
        "tag",
        "--list",
        "--merged",
        TAGS_REF,
        "--sort=-v:refname",
        "v[0-9]*",
    )
}

fun makeTagLines(): List<String> {
    return listOf(TAGS_LAST, "v1.1.0")
}

fun makeResolveArgs(): List<String> {
    return listOf(
        "rev-parse",
        "--verify",
        "origin/dev^{commit}",
    )
}

fun makeRangeLogArgs(): List<String> {
    return listOf(
        "log",
        "--format=%x1e%s",
        "--name-only",
        "v1.2.0..origin/dev",
    )
}

fun makeFullLogArgs(): List<String> {
    return listOf(
        "log",
        "--format=%x1e%s",
        "--name-only",
        TAGS_REF,
    )
}

fun makeTagCommits(): List<ReleaseCommit> {
    return listOf(
        ReleaseCommit(
            subject = "Команда task release (#410)",
            paths = listOf("scripts/app/Release.kt", "docs/commands/release.md"),
        ),
        ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md")),
    )
}

// История из этих же ответов git — и для GitFactsSpec: факты git собирают её через GitTags.
fun makeTagHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = TAGS_COMMIT,
        commits = makeTagCommits(),
        lastTag = TAGS_LAST,
    )
}
