package io.github.nakulov.standards.setup

/**
 * Плагин стандарта в `enabledPlugins`: [MISSING] — ключа нет или значение не `true`/`false`, [ENABLED] — `true`,
 * [DISABLED_BY_PROJECT] — `false`: решение проекта, стандарт его не переписывает.
 */
enum class PluginState {
    MISSING,
    ENABLED,
    DISABLED_BY_PROJECT,
}
