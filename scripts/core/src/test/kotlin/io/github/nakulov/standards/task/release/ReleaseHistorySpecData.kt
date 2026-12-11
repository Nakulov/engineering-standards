package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision

const val HISTORY_COMMIT = "4f2a9c1e"
const val HISTORY_TAG = "v1.1.0"
const val HISTORY_BAD_TAG = "v1.x"
const val HISTORY_FEATURE_NOTE = "Команда task release (#410) — docs, scripts"
const val HISTORY_FIX_NOTE = "Опечатка в README (#409) — README.md"
const val HISTORY_NO_WORKFLOW = "в origin/dev нет .github/workflows/release.yml — тегу нечего запускать: " +
    "образец — README «Подключение», шаг «Выпуск»"

fun makeHistoryCommits(): List<ReleaseCommit> {
    return listOf(
        ReleaseCommit(
            subject = "Команда task release (#410)",
            paths = listOf(
                "scripts/app/src/main/kotlin/Release.kt",
                "docs/commands/release.md",
                "scripts/core/src/main/kotlin/Release.kt",
            ),
        ),
        ReleaseCommit(subject = "Опечатка в README (#409)", paths = listOf(element = "README.md")),
    )
}

fun makeTaggedHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = makeHistoryCommits(),
        hasWorkflow = true,
        lastTag = HISTORY_TAG,
    )
}

fun makeFirstHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = makeHistoryCommits(),
        hasWorkflow = true,
    )
}

fun makeEmptyHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = emptyList(),
        hasWorkflow = true,
        lastTag = HISTORY_TAG,
    )
}

fun makeBadTagHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = makeHistoryCommits(),
        hasWorkflow = true,
        lastTag = HISTORY_BAD_TAG,
    )
}

fun makeNoWorkflowHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = makeHistoryCommits(),
        hasWorkflow = false,
        lastTag = HISTORY_TAG,
    )
}

fun makeNoWorkflowEmptyHistory(): ReleaseHistory {
    return ReleaseHistory(
        commit = HISTORY_COMMIT,
        commits = emptyList(),
        hasWorkflow = false,
        lastTag = HISTORY_TAG,
    )
}

fun makeNoWorkflowRefusal(): Decision.Refused {
    return Decision.Refused(text = HISTORY_NO_WORKFLOW)
}

fun makeTaggedDraft(): Decision.Proceed {
    return Decision.Proceed(
        actions = emptyList(),
        notes = listOf(
            "прошлый выпуск: v1.1.0",
            "следующий: patch 1.1.1, minor 1.2.0, major 2.0.0",
            HISTORY_FEATURE_NOTE,
            HISTORY_FIX_NOTE,
        ),
    )
}

fun makeFirstDraft(): Decision.Proceed {
    return Decision.Proceed(
        actions = emptyList(),
        notes = listOf(
            "выпусков нет",
            "следующий: patch 0.0.1, minor 0.1.0, major 1.0.0",
            HISTORY_FEATURE_NOTE,
            HISTORY_FIX_NOTE,
        ),
    )
}

fun makeNothingNewRefusal(): Decision.Refused {
    return Decision.Refused(text = "в origin/dev нет изменений после v1.1.0 — выпускать нечего")
}

fun makeBadTagRefusal(): Decision.Refused {
    return Decision.Refused(text = "тег v1.x не в формате vX.Y.Z — уберите его: git push origin --delete v1.x")
}
