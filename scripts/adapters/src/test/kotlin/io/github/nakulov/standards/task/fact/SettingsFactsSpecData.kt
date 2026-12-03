package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.MarketplaceState
import io.github.nakulov.standards.setup.PluginSettingsFacts
import io.github.nakulov.standards.setup.PluginState
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories

const val SETTINGS_FACTS_PATH = "/repo/.claude/settings.json"
const val MANIFEST_FACTS_PATH = "/repo/.claude-plugin/plugin.json"
const val SETTINGS_FACTS_TASK_RULE = "Bash(task:*)"
const val SETTINGS_FACTS_JOURNAL_RULE = "Edit(/plans/journal/**)"
const val CONNECTED_SETTINGS_TEXT = "{\"extraKnownMarketplaces\": {\"engineering-standards\": {\"source\": " +
    "{\"repo\": \"Nakulov/engineering-standards\", \"source\": \"github\"}}}, \"enabledPlugins\": " +
    "{\"engineering-standards@engineering-standards\": true}, \"permissions\": {\"allow\": [\"Bash(task:*)\", " +
    "\"Edit(/plans/journal/**)\"]}}"
const val FOREIGN_SETTINGS_TEXT = "{\"extraKnownMarketplaces\": {\"engineering-standards\": {\"source\": " +
    "{\"source\": \"directory\", \"path\": \"/tmp/standards\"}}}}"
const val FOREIGN_SETTINGS_WAS = "{\"source\":{\"source\":\"directory\",\"path\":\"/tmp/standards\"}}"
const val DISABLED_SETTINGS_TEXT = "{\"enabledPlugins\": {\"engineering-standards@engineering-standards\": false}}"
const val STRING_PLUGIN_SETTINGS_TEXT = "{\"enabledPlugins\": {\"engineering-standards@engineering-standards\": " +
    "\"true\"}}"
const val MIXED_ALLOW_SETTINGS_TEXT = "{\"permissions\": {\"allow\": [\"Read\", 1, {\"x\": true}, " +
    "\"Bash(task:*)\"]}}"
const val STANDARD_MANIFEST_TEXT = "{\"name\": \"engineering-standards\", \"version\": \"1.0.0\"}"
const val OTHER_MANIFEST_TEXT = "{\"name\": \"other-plugin\"}"
const val BROKEN_MANIFEST_TEXT = "{\"a\""
const val BROKEN_MANIFEST_MESSAGE = ".claude-plugin/plugin.json: не разбирается как JSON — поправьте вручную: " +
    "Unexpected JSON token at offset 3: Expected colon ':', but had 'EOF' instead at path: \$\nJSON input: {\"a\""
const val UNREADABLE_MANIFEST_MESSAGE = "/repo/.claude-plugin/plugin.json: не прочитан — проверьте права"

// Папка на месте манифеста: Jimfs не проверяет права, чтение падает на папке.
fun makeManifestFolder(fileSystem: FileSystem): Path {
    return fileSystem.getPath(MANIFEST_FACTS_PATH)
        .createDirectories()
}

fun makeEmptyPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = emptyList(),
    )
}

fun makeConnectedPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Standard,
        plugin = PluginState.ENABLED,
        allow = listOf(SETTINGS_FACTS_TASK_RULE, SETTINGS_FACTS_JOURNAL_RULE),
    )
}

fun makeForeignPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Other(was = FOREIGN_SETTINGS_WAS),
        plugin = PluginState.MISSING,
        allow = emptyList(),
    )
}

fun makeDisabledPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.DISABLED_BY_PROJECT,
        allow = emptyList(),
    )
}

fun makeMixedAllowPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = false,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = listOf("Read", SETTINGS_FACTS_TASK_RULE),
    )
}

fun makeStandardRepositoryPluginSettingsFacts(): PluginSettingsFacts {
    return PluginSettingsFacts(
        isStandardRepository = true,
        marketplace = MarketplaceState.Missing,
        plugin = PluginState.MISSING,
        allow = emptyList(),
    )
}
