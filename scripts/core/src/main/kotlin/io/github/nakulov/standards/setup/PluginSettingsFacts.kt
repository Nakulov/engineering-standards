package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

private const val AREA = "подключение"
private const val SETTINGS = ".claude/settings.json"
private const val PLUGIN = "engineering-standards@engineering-standards"
private const val STANDARD_REPOSITORY = "$SETTINGS: репозиторий стандарта — маркетплейс и enabledPlugins не " +
    "пишутся: подключение через claude --plugin-dir ."
private const val DISABLED = "$SETTINGS: плагин $PLUGIN выключен проектом (false) — стандарт не переписывает " +
    "решение проекта"

// Журналы и сообщение коммита — без запроса доступа.
private val RULES = listOf("Bash(task:*)", "Edit(/plans/journal/**)")

/**
 * Факты подключения плагина в `.claude/settings.json`: [isStandardRepository] — репозиторий самого стандарта,
 * [allow] — строки `permissions.allow` проекта.
 */
data class PluginSettingsFacts(
    val isStandardRepository: Boolean,
    val marketplace: MarketplaceState,
    val plugin: PluginState,
    val allow: List<String>,
)

/**
 * Подключение плагина: стандарт владеет маркетплейсом, `enabledPlugins` и своими разрешениями; недостающее
 * дописывается, чужое не трогается. Чужой источник маркетплейса — удаляющее действие (`--confirm`); плагин выключен
 * проектом — отклонение без действия. В репозитории стандарта плагин подключается `--plugin-dir` — только разрешения
 * и заметка.
 */
fun PluginSettingsFacts.decidePluginSettings(): StepResult {
    val allowActions = RULES.filter { rule -> rule !in allow }
        .map { rule -> FileAction.AddAllow(rule = rule) }
    if (isStandardRepository) {
        return StepResult(
            area = AREA,
            actions = allowActions,
            messages = listOf(StepMessage(kind = MessageKind.NOTE, text = STANDARD_REPOSITORY)),
        )
    }
    val messages = if (plugin == PluginState.DISABLED_BY_PROJECT) {
        listOf(StepMessage(kind = MessageKind.DEVIATION, text = DISABLED))
    } else {
        emptyList()
    }
    return StepResult(
        area = AREA,
        actions = listOfNotNull(findMarketplaceAction(), findPluginAction()) + allowActions,
        messages = messages,
    )
}

private fun PluginSettingsFacts.findMarketplaceAction(): FileAction? {
    return when (marketplace) {
        MarketplaceState.Missing -> FileAction.AddMarketplace
        MarketplaceState.Standard -> null
        is MarketplaceState.Other -> FileAction.ReplaceMarketplace(was = marketplace.was)
    }
}

private fun PluginSettingsFacts.findPluginAction(): FileAction? {
    return when (plugin) {
        PluginState.MISSING -> FileAction.EnablePlugin
        PluginState.ENABLED, PluginState.DISABLED_BY_PROJECT -> null
    }
}
