package io.github.nakulov.standards.repochecks

import io.github.nakulov.standards.task.newtask.IssueTemplate
import kotlin.io.path.readText

// Вне стандарта: функция читает шаблон репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
/** Настоящий шаблон задачи типа [type] этого репозитория. */
fun readProjectTemplate(type: String): String {
    return RepoRoot.path
        .resolve(IssueTemplate.FOLDER)
        .resolve(/* other = */ "$type.md")
        .readText()
}
