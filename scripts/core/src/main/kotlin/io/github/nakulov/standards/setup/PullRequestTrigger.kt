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
