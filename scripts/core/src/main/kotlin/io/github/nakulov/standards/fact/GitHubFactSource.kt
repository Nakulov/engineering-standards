package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.EnvironmentFacts

/** Факты GitHub и доски для решения команды — только чтение; реализация — в `:adapters`. */
interface GitHubFactSource {

    fun getTask(number: Int): TaskFacts

    /** Тело задачи [number] — для частей плана. */
    fun getIssueBody(number: Int): String

    /** PR, открытый из ветки [branch], или `null`. */
    fun findPullRequest(branch: String): PullRequestFacts?

    /** Права токена `gh` и пользователя в репозитории папки — для проверки окружения `setup`. */
    fun getEnvironment(): EnvironmentFacts
}
