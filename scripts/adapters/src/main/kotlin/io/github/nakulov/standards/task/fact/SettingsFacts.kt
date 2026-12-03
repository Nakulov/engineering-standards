package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.SettingsFactSource
import io.github.nakulov.standards.setup.MarketplaceState
import io.github.nakulov.standards.setup.PluginSettingsFacts
import io.github.nakulov.standards.setup.PluginState
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.settings.PluginSettingsFile
import jakarta.inject.Inject
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val MANIFEST = ".claude-plugin/plugin.json"
private const val NAME = "name"
private const val STANDARD_NAME = "engineering-standards"

/**
 * Факты подключения плагина: `.claude/settings.json` — через [PluginSettingsFile], признак репозитория самого
 * стандарта — `name` манифеста `.claude-plugin/plugin.json` от корня репозитория. Отдельно от [FileFacts]: там 10
 * функций — порог `TooManyFunctions`.
 */
class SettingsFacts
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
    private val settingsFile: PluginSettingsFile,
) : SettingsFactSource {

    // Нестроковые элементы allow в факты не попадают и в файле остаются: их не пишет стандарт.
    override fun getPluginSettings(): PluginSettingsFacts {
        val settings = settingsFile.read()
        return PluginSettingsFacts(
            isStandardRepository = isStandardRepository(),
            marketplace = findMarketplaceState(settings),
            plugin = findPluginState(settings),
            allow = settingsFile.getAllow(settings)
                .filterIsInstance<JsonPrimitive>()
                .filter { item -> item.isString }
                .map { item -> item.content },
        )
    }

    // Нет манифеста — не стандарт; битый — сбой: от признака зависит, пишется ли маркетплейс.
    private fun isStandardRepository(): Boolean {
        val manifest = fileSystem.getPath(repository.root())
            .resolve(MANIFEST)
        if (manifest.notExists()) return false
        val name = (parseManifest(manifest) as? JsonObject)?.get(NAME)
        return name == JsonPrimitive(value = STANDARD_NAME)
    }

    // Сообщение kotlinx — как есть, как в PluginSettingsFile: в нём смещение до места ошибки.
    private fun parseManifest(manifest: Path): JsonElement {
        return try {
            Json.parseToJsonElement(manifest.readText())
        } catch (error: SerializationException) {
            throw TaskError.Failure(
                message = "$MANIFEST: не разбирается как JSON — поправьте вручную: ${error.message}",
                cause = error,
            )
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$manifest: не прочитан — проверьте права", cause = error)
        }
    }

    private fun findMarketplaceState(settings: JsonObject): MarketplaceState {
        val marketplaces = settingsFile.getObject(settings, PluginSettingsFile.MARKETPLACES)
        val current = marketplaces[PluginSettingsFile.MARKETPLACE_NAME]
        return when (current) {
            null -> MarketplaceState.Missing
            PluginSettingsFile.STANDARD_MARKETPLACE -> MarketplaceState.Standard
            else -> MarketplaceState.Other(was = current.toString())
        }
    }

    // Значение не true/false — как нет ключа: стандарт перезапишет его на true.
    private fun findPluginState(settings: JsonObject): PluginState {
        val plugins = settingsFile.getObject(settings, PluginSettingsFile.ENABLED_PLUGINS)
        return when (plugins[PluginSettingsFile.PLUGIN]) {
            JsonPrimitive(value = true) -> PluginState.ENABLED
            JsonPrimitive(value = false) -> PluginState.DISABLED_BY_PROJECT
            else -> PluginState.MISSING
        }
    }
}
