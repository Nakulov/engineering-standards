package io.github.nakulov.standards.fact

import io.github.nakulov.standards.setup.PluginSettingsFacts

/** Факты подключения плагина для шага `setup` — только чтение; реализация — `:adapters`. */
interface SettingsFactSource {

    /** `.claude/settings.json` проекта и признак репозитория самого стандарта. */
    fun getPluginSettings(): PluginSettingsFacts
}
