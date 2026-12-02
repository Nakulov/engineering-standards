package io.github.nakulov.standards.fact

/**
 * PR ветки [number]: слит ли; [isClosingIssue] — PR закрывает задачу (`Closes`), а не `Part of`.
 */
data class PullRequestFacts(
    val number: Int,
    val isMerged: Boolean,
    val isClosingIssue: Boolean,
)
