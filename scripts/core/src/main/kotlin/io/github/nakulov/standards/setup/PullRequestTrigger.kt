package io.github.nakulov.standards.setup

/**
 * Триггер `pull_request` или `pull_request_target` workflow с проверкой `check`: для PR в какие ветки он запускает
 * прогон. Шаблоны веток — фильтры GitHub Actions.
 */
sealed interface PullRequestTrigger {

    /** Без фильтра веток — любой PR. */
    data object AnyBranch : PullRequestTrigger

    /** `branches`: PR только в ветки по [patterns]. */
    data class Branches(
        val patterns: List<String>,
    ) : PullRequestTrigger

    /** `branches-ignore`: PR во все ветки, кроме [patterns]. */
    data class BranchesIgnore(
        val patterns: List<String>,
    ) : PullRequestTrigger
}

// Шаблон с `!`, `?`, `+`, `[]` — запуск для ветки не определить: решение по такому триггеру было бы догадкой.
internal fun PullRequestTrigger.hasUnsupportedPattern(): Boolean {
    return when (this) {
        PullRequestTrigger.AnyBranch -> false
        is PullRequestTrigger.Branches -> hasUnsupported(patterns)
        is PullRequestTrigger.BranchesIgnore -> hasUnsupported(patterns)
    }
}

internal fun PullRequestTrigger.canRunFor(branch: String): Boolean {
    return when (this) {
        PullRequestTrigger.AnyBranch -> true
        is PullRequestTrigger.Branches -> patterns.any { pattern -> BranchGlob(pattern).isMatching(branch) }
        is PullRequestTrigger.BranchesIgnore -> patterns.none { pattern -> BranchGlob(pattern).isMatching(branch) }
    }
}

private fun hasUnsupported(patterns: List<String>): Boolean {
    return patterns.any { pattern -> !BranchGlob(pattern).isSupported }
}
