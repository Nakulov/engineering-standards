package io.github.nakulov.standards.repochecks

import kotlin.io.path.readText

private const val HOOKS = "hooks/hooks.json"

// Вне стандарта: функция читает настройки хуков плагина прямо в тесте, без интерфейса — проверяется файл, а не код.
fun readHooksJson(): String {
    return RepoRoot.path
        .resolve(HOOKS)
        .readText()
}
