package io.github.nakulov.standards.repochecks

import io.github.nakulov.standards.task.github.PrBody
import kotlin.io.path.readText

private const val TEMPLATE = "templates/github/pull_request_template.md"
private const val CHECK = "./gradlew test"

// Вне стандарта: функция читает шаблон PR репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
// Тело собирается, как его соберёт task pr: связь Closes #13, одна пройденная проверка.
fun composeRepoTemplateBody(): String {
    val template = RepoRoot.path
        .resolve(TEMPLATE)
        .readText()
    return PrBody.compose(
        text = template,
        link = "Closes #13",
        checks = listOf(CHECK),
    )
}
