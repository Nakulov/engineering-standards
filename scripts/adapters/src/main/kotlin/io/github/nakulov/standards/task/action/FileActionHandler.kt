package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.settings.PluginSettingsFile
import jakarta.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText

/**
 * Выполнение действий области файлов: запись и удаление от корня репозитория папки `-C`, поле
 * `.claude/settings.json` и ссылка на машине. Сбой записи — [TaskError.Failure] (код 2): шаг останавливается, отката
 * нет, повторный `setup` перечитывает факты.
 */
class FileActionHandler
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
    private val settingsFile: PluginSettingsFile,
) {

    fun perform(action: FileAction) {
        when (action) {
            is FileAction.WriteFile -> writeFile(action)
            is FileAction.LinkFile -> linkFile(action)
            FileAction.AddMarketplace, is FileAction.ReplaceMarketplace -> setMarketplace()
            FileAction.EnablePlugin -> enablePlugin()
            is FileAction.AddAllow -> addAllow(action.rule)
            is FileAction.DeleteFile -> deleteFile(action)
            is FileAction.CopyFiles -> copyFiles(action)
        }
    }

    private fun writeFile(action: FileAction.WriteFile) {
        val file = fileSystem.getPath(repository.root())
            .resolve(action.path)
        try {
            file.parent
                .createDirectories()
            file.writeText(action.content)
        } catch (error: IOException) {
            throw createFailure(file, error)
        }
    }

    // Ссылка заменяет то, что стоит на её месте: обёртку прошлой версии от чужой программы отличило решение.
    private fun linkFile(action: FileAction.LinkFile) {
        val link = fileSystem.getPath(action.link)
        try {
            link.parent
                .createDirectories()
            link.deleteIfExists()
            link.createSymbolicLinkPointingTo(fileSystem.getPath(action.target))
        } catch (error: IOException) {
            throw createFailure(link, error)
        }
    }

    // Источник — целиком эталон: и новый маркетплейс, и замена чужого.
    private fun setMarketplace() {
        setSettingsValue(
            parentKey = PluginSettingsFile.MARKETPLACES,
            key = FileAction.STANDARD_NAME,
            value = PluginSettingsFile.STANDARD_MARKETPLACE,
        )
    }

    private fun enablePlugin() {
        setSettingsValue(
            parentKey = PluginSettingsFile.ENABLED_PLUGINS,
            key = FileAction.PLUGIN,
            value = JsonPrimitive(value = true),
        )
    }

    // Правило — в конец allow: правила проекта остаются на своих местах.
    private fun addAllow(rule: String) {
        val allow = settingsFile.getAllow(settingsFile.read())
        setSettingsValue(
            parentKey = PluginSettingsFile.PERMISSIONS,
            key = PluginSettingsFile.ALLOW,
            value = JsonArray(content = allow + JsonPrimitive(value = rule)),
        )
    }

    private fun deleteFile(action: FileAction.DeleteFile) {
        val file = fileSystem.getPath(repository.root())
            .resolve(action.path)
        try {
            file.deleteIfExists()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не удалён — проверьте права на ${file.parent}", cause = error)
        }
    }

    // Файл в копии заменяется: копия новая, файл из ветки — не тот, что нужен этой машине.
    private fun copyFiles(action: FileAction.CopyFiles) {
        action.paths.forEach { path ->
            val source = fileSystem.getPath(action.from, path)
            val target = fileSystem.getPath(action.to, path)
            try {
                target.parent
                    .createDirectories()
                source.copyTo(target, overwrite = true)
            } catch (error: IOException) {
                throw TaskError.Failure(message = "$source: не скопирован в ${action.to}", cause = error)
            }
        }
    }

    // Файл перечитывается на каждое действие: предыдущее действие прохода уже записало своё поле.
    private fun setSettingsValue(
        parentKey: String,
        key: String,
        value: JsonElement,
    ) {
        val settings = settingsFile.setValue(
            settings = settingsFile.read(),
            parentKey = parentKey,
            key = key,
            value = value,
        )
        settingsFile.write(settings)
    }

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun createFailure(file: Path, error: IOException): TaskError.Failure {
        return TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
    }
}
