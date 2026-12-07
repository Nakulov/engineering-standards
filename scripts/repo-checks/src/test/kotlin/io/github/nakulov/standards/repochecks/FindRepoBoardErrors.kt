package io.github.nakulov.standards.repochecks

import io.github.nakulov.standards.lifecycle.Status
import kotlin.io.path.readText

// Вне стандарта: функция читает файл репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
// Ошибки раздела «Доска» `docs/workflow.md` против `Status` из :core (`Status.title` — название на доске).
fun findRepoBoardErrors(): List<String> {
    val workflow = RepoRoot.path
        .resolve(/* other = */ "docs/workflow.md")
        .readText()
    val statuses = Status.entries
        .map { status -> status.title }
    return findBoardErrors(workflow, statuses)
}
