package io.github.nakulov.standards.task.settings

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val SETTINGS_ROOT = "/repo"
const val SETTINGS_PATH = "/repo/.claude/settings.json"
const val SETTINGS_FOLDER = "/repo/.claude"
const val SETTINGS_MODEL = "model"
const val SETTINGS_OPUS = "opus"
const val SETTINGS_OTHER_PLUGIN = "other@market"
const val SETTINGS_READ_RULE = "Read"
const val SETTINGS_TASK_RULE = "Bash(task:*)"
const val PROJECT_SETTINGS_TEXT = "{\"model\": \"opus\", \"enabledPlugins\": {\"other@market\": false}}"
const val BLANK_SETTINGS_TEXT = " \n"
const val BROKEN_SETTINGS_TEXT = "{\"model\": \"opus\", oops}"
const val ARRAY_SETTINGS_TEXT = "[]\n"
const val NOT_JSON_MESSAGE = ".claude/settings.json: не разбирается как JSON — поправьте вручную: Unexpected JSON " +
    "token at offset 18: Expected quotation mark '\"', but had 'o' instead at path: \$\nJSON input: " +
    "{\"model\": \"opus\", oops}"
const val NOT_OBJECT_MESSAGE = ".claude/settings.json: ожидается объект {…} на верхнем уровне"
const val UNREADABLE_SETTINGS_MESSAGE = "/repo/.claude/settings.json: не прочитан — проверьте права"
const val PLUGINS_NOT_OBJECT_MESSAGE = ".claude/settings.json: enabledPlugins — ожидается объект {…}"
const val ALLOW_NOT_ARRAY_MESSAGE = ".claude/settings.json: permissions.allow — ожидается массив […]"
const val UNWRITABLE_SETTINGS_MESSAGE = "/repo/.claude/settings.json: не записан — проверьте права на /repo/.claude"
const val WRITTEN_SETTINGS_TEXT = "{\n  \"model\": \"опус\",\n  \"hooks\": {},\n  \"permissions\": {\n" +
    "    \"allow\": [\n      \"Bash(task:*)\"\n    ],\n    \"deny\": []\n  }\n}\n"

fun makeSettingsFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

// Файл с текстом и папками над ним — состояние диска до чтения.
fun makeSettingsFile(
    fileSystem: FileSystem,
    path: String,
    text: String,
): Path {
    val file = fileSystem.getPath(path)
    file.parent
        .createDirectories()
    file.writeText(text)
    return file
}

// Папка на месте файла: Jimfs не проверяет права, чтение и запись падают на папке.
fun makeSettingsFolder(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
        .createDirectories()
}

fun makeEmptySettings(): JsonObject {
    return JsonObject(content = emptyMap())
}

fun makeProjectSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
            "enabledPlugins" to makeOtherPlugins(),
        ),
    )
}

fun makeOtherPlugins(): JsonObject {
    return JsonObject(content = mapOf(SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = false)))
}

fun makeAllowSettings(): JsonObject {
    return JsonObject(
        content = mapOf("permissions" to JsonObject(content = mapOf("allow" to makeReadAllow()))),
    )
}

fun makeReadAllow(): JsonArray {
    return JsonArray(content = listOf(JsonPrimitive(value = SETTINGS_READ_RULE)))
}

fun makeEmptyAllow(): JsonArray {
    return JsonArray(content = emptyList())
}

fun makeBrokenPluginsSettings(): JsonObject {
    return JsonObject(content = mapOf("enabledPlugins" to JsonPrimitive(value = true)))
}

fun makeBrokenAllowSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            "permissions" to JsonObject(content = mapOf("allow" to JsonPrimitive(value = SETTINGS_READ_RULE))),
        ),
    )
}

fun makeTaskAllow(): JsonArray {
    return JsonArray(content = listOf(JsonPrimitive(value = SETTINGS_TASK_RULE)))
}

fun makeWrittenSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            SETTINGS_MODEL to JsonPrimitive(value = "опус"),
            "hooks" to makeEmptySettings(),
            "permissions" to JsonObject(content = mapOf("allow" to makeTaskAllow(), "deny" to makeEmptyAllow())),
        ),
    )
}

fun makePluginAddedSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
            "enabledPlugins" to JsonObject(
                content = mapOf(
                    SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = false),
                    "engineering-standards@engineering-standards" to JsonPrimitive(value = true),
                ),
            ),
        ),
    )
}

fun makeOtherPluginEnabledSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
            "enabledPlugins" to JsonObject(content = mapOf(SETTINGS_OTHER_PLUGIN to JsonPrimitive(value = true))),
        ),
    )
}

fun makePermissionsAddedSettings(): JsonObject {
    return JsonObject(
        content = mapOf(
            SETTINGS_MODEL to JsonPrimitive(value = SETTINGS_OPUS),
            "enabledPlugins" to makeOtherPlugins(),
            "permissions" to JsonObject(content = mapOf("allow" to makeTaskAllow())),
        ),
    )
}
