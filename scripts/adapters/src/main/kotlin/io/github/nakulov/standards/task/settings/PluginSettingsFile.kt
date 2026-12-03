package io.github.nakulov.standards.task.settings

import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import jakarta.inject.Inject
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.notExists
import kotlin.io.path.readText
import kotlin.io.path.writeText

private const val INDENT = "  "
private const val NEW_LINE = "\n"
private const val SOURCE = "source"
private const val NOT_JSON = "не разбирается как JSON — поправьте вручную"
private const val NOT_OBJECT = "ожидается объект {…}"
private val EMPTY_OBJECT = JsonObject(content = emptyMap())
private val EMPTY_ARRAY = JsonArray(content = emptyList())

// prettyPrintIndent — экспериментальный API kotlinx; отступ 2 требуют .editorconfig и JSON-FMT-1, по умолчанию — 4.
@OptIn(ExperimentalSerializationApi::class)
private val SETTINGS_JSON = Json {
    prettyPrint = true
    prettyPrintIndent = INDENT
}

/**
 * `.claude/settings.json` проекта от корня репозитория папки `-C` — деревом kotlinx: чужие ключи и их порядок
 * сохраняются. Запись — с отступом 2 и переводом строки в конце (JSON-FMT-1). Нет файла или он пустой — пустой
 * объект: ключи стандарта дописываются. Не JSON, не та форма, сбой чтения или записи — [TaskError.Failure]: битый файл
 * не перезаписывается молча.
 */
class PluginSettingsFile
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
) {

    companion object {

        const val PATH = ".claude/settings.json"
        const val MARKETPLACES = "extraKnownMarketplaces"
        const val MARKETPLACE_NAME = "engineering-standards"
        const val ENABLED_PLUGINS = "enabledPlugins"
        const val PLUGIN = "engineering-standards@engineering-standards"
        const val PERMISSIONS = "permissions"
        const val ALLOW = "allow"
        val STANDARD_MARKETPLACE = JsonObject(
            content = mapOf(
                SOURCE to JsonObject(
                    content = mapOf(
                        SOURCE to JsonPrimitive(value = "github"),
                        "repo" to JsonPrimitive(value = "Nakulov/engineering-standards"),
                    ),
                ),
            ),
        )
    }

    fun read(): JsonObject {
        val file = getFile()
        val text = if (file.notExists()) "" else readText(file)
        if (text.isBlank()) return EMPTY_OBJECT
        return parse(text) as? JsonObject ?: throw TaskError.Failure(message = "$PATH: $NOT_OBJECT на верхнем уровне")
    }

    fun write(settings: JsonObject) {
        val file = getFile()
        val text = SETTINGS_JSON.encodeToString(JsonElement.serializer(), settings) + NEW_LINE
        try {
            file.parent
                .createDirectories()
            file.writeText(text)
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
        }
    }

    /** Объект под [key] в [parent]: ключа нет — пустой объект, не объект — сбой. */
    fun getObject(parent: JsonObject, key: String): JsonObject {
        val value = parent[key] ?: return EMPTY_OBJECT
        return value as? JsonObject ?: throw TaskError.Failure(message = "$PATH: $key — $NOT_OBJECT")
    }

    /** `permissions.allow`: нет — пустой массив, не массив — сбой. */
    fun getAllow(settings: JsonObject): JsonArray {
        val value = getObject(settings, PERMISSIONS)[ALLOW] ?: return EMPTY_ARRAY
        return value as? JsonArray
            ?: throw TaskError.Failure(message = "$PATH: $PERMISSIONS.$ALLOW — ожидается массив […]")
    }

    /**
     * [settings] с [value] под [key] в объекте [parentKey]: существующий ключ меняется на своём месте, новый — в конце
     * объекта; объекта нет — создаётся в конце [settings].
     */
    fun setValue(
        settings: JsonObject,
        parentKey: String,
        key: String,
        value: JsonElement,
    ): JsonObject {
        val parent = JsonObject(content = getObject(settings, parentKey) + (key to value))
        return JsonObject(content = settings + (parentKey to parent))
    }

    private fun getFile(): Path {
        return fileSystem.getPath(repository.root())
            .resolve(PATH)
    }

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun readText(file: Path): String {
        return try {
            file.readText()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
        }
    }

    // Сообщение kotlinx — как есть: в нём смещение и путь до места ошибки.
    private fun parse(text: String): JsonElement {
        return try {
            SETTINGS_JSON.parseToJsonElement(text)
        } catch (error: SerializationException) {
            throw TaskError.Failure(message = "$PATH: $NOT_JSON: ${error.message}", cause = error)
        }
    }
}
