package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction

const val INITIAL_AREA = "ветки"
const val INITIAL_MESSAGE = "Начальная настройка по стандарту"
const val INITIAL_LOCAL_COMMITS = "на сервере коммитов нет, а локально есть — отправьте их сами (ветка dev), " +
    "затем запустите setup"
const val INITIAL_HISTORY = "основная ветка main, по стандарту dev — в ней история, переход делает человек"
const val INITIAL_DEV_EXISTS = "основная ветка main, ветка dev уже есть — какую оставить, решает человек"

fun makeLocalCommitsBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = true)
}

fun makeEmptyRepositoryBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Empty(hasLocalCommits = false)
}

fun makeDevDefaultBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "dev",
        hasHistory = true,
        hasDev = true,
    )
}

fun makeMainHistoryBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = true,
        hasDev = false,
    )
}

fun makeMainWithDevBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = true,
    )
}

fun makeBareMainBranchFacts(): InitialBranchFacts {
    return InitialBranchFacts.Present(
        defaultBranch = "main",
        hasHistory = false,
        hasDev = false,
    )
}

fun makeLocalCommitsResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_LOCAL_COMMITS)
}

fun makeFirstCommitResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = listOf(
            GitAction.CommitFirst(
                branch = "dev",
                message = INITIAL_MESSAGE,
                paths = listOf(
                    ".github",
                    ".gitignore",
                    ".editorconfig",
                    ".claude/settings.json",
                ),
            ),
            GitAction.PushBranch(branch = "dev"),
            GitHubAction.SetDefaultBranch(name = "dev", isDestructive = false),
        ),
        messages = emptyList(),
    )
}

fun makeDevDefaultResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeMainHistoryResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_HISTORY)
}

fun makeMainWithDevResult(): StepResult {
    return makeBranchDeviationResult(text = INITIAL_DEV_EXISTS)
}

fun makeReplaceMainResult(): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = listOf(
            GitHubAction.CreateBranch(
                name = "dev",
                from = "main",
                isDestructive = true,
            ),
            GitHubAction.SetDefaultBranch(name = "dev", isDestructive = true),
            GitHubAction.DeleteBranch(name = "main"),
        ),
        messages = emptyList(),
    )
}

private fun makeBranchDeviationResult(text: String): StepResult {
    return StepResult(
        area = INITIAL_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}
