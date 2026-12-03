package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

const val PLUGIN_AREA = "подключение"
const val PLUGIN_TASK_RULE = "Bash(task:*)"
const val PLUGIN_JOURNAL_RULE = "Edit(/plans/journal/**)"
const val PLUGIN_FOREIGN_SOURCE = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
const val PLUGIN_STANDARD_NOTE = ".claude/settings.json: репозиторий стандарта — маркетплейс и enabledPlugins " +
    "не пишутся: подключение через claude --plugin-dir ."
const val PLUGIN_DISABLED_DEVIATION = ".claude/settings.json: плагин engineering-standards@engineering-standards " +
    "выключен проектом (false) — стандарт не переписывает решение проекта"

fun makeConnectedPluginFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Standard,
        plugin = PluginState.ENABLED,
        allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
    )
}

fun makeEmptyPluginFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = emptyList(),
    )
}

fun makeForeignMarketplaceFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Other(was = PLUGIN_FOREIGN_SOURCE),
        plugin = PluginState.ENABLED,
        allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
    )
}

fun makeDisabledPluginFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Standard,
        plugin = PluginState.DISABLED_BY_PROJECT,
        allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
    )
}

fun makeTaskRuleOnlyFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Standard,
        plugin = PluginState.ENABLED,
        allow = listOf("Read", PLUGIN_TASK_RULE),
    )
}

fun makeBareStandardRepositoryFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = true,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = emptyList(),
    )
}

fun makeAllowedStandardRepositoryFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = true,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = listOf(PLUGIN_TASK_RULE, PLUGIN_JOURNAL_RULE),
    )
}

fun makeConnectedPluginResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeEmptySettingsResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = listOf(
            FileAction.AddMarketplace,
            FileAction.EnablePlugin,
            FileAction.AddAllow(rule = PLUGIN_TASK_RULE),
            FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE),
        ),
        messages = emptyList(),
    )
}

fun makeForeignMarketplaceResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = listOf(FileAction.ReplaceMarketplace(was = PLUGIN_FOREIGN_SOURCE)),
        messages = emptyList(),
    )
}

fun makeDisabledPluginResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = PLUGIN_DISABLED_DEVIATION)),
    )
}

fun makeJournalRuleResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = listOf(FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE)),
        messages = emptyList(),
    )
}

fun makeBareStandardRepositoryResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = listOf(
            FileAction.AddAllow(rule = PLUGIN_TASK_RULE),
            FileAction.AddAllow(rule = PLUGIN_JOURNAL_RULE),
        ),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = PLUGIN_STANDARD_NOTE)),
    )
}

fun makeAllowedStandardRepositoryResult(): StepResult {
    return StepResult(
        area = PLUGIN_AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = PLUGIN_STANDARD_NOTE)),
    )
}
