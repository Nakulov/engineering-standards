package io.github.nakulov.standards.fact

/** Факты GitHub и доски для решения команды — только чтение; реализация — в `:adapters`. */
interface GitHubFactSource {

    fun getTask(number: Int): TaskFacts

    /** PR, открытый из ветки [branch], или `null`. */
    fun findPullRequest(branch: String): PullRequestFacts?
}
