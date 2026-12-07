package io.github.nakulov.standards.repochecks

import kotlin.io.path.readText

private const val TEMPLATE = "templates/github/stage.md"

// Вне стандарта: функция читает шаблон этапа репозитория прямо в тесте, без интерфейса — проверяется файл, а не код.
fun readStageTemplate(): String {
    return RepoRoot.path
        .resolve(TEMPLATE)
        .readText()
}
