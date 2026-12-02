package io.github.nakulov.standards.fact

/**
 * Сбор фактов для решения команды — только чтение; реализация — в `:adapters`. Кусок собирается целиком, оболочка
 * команды берёт нужные куски.
 */
interface FactSource {

    fun getWorkspace(): Workspace

    fun getTask(number: Int): TaskFacts

    /** Ветка [name]; `git fetch` — внутри: расхождение с origin считается по свежему origin. */
    fun getBranch(name: String): BranchFacts

    /** PR, открытый из ветки [branch], или `null`. */
    fun findPullRequest(branch: String): PullRequestFacts?
}
