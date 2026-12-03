package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitRepository
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteIfExists
import kotlin.io.path.writeText

/**
 * Выполнение действий области файлов: запись от корня репозитория папки `-C` и ссылка на машине. Сбой записи —
 * [TaskError.Failure] (код 2): шаг останавливается, отката нет, повторный `setup` перечитывает факты.
 */
class FileActionHandler
@Inject constructor(
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
) {

    fun perform(action: FileAction) {
        when (action) {
            is FileAction.WriteFile -> writeFile(action)
            is FileAction.LinkFile -> linkFile(action)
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

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun createFailure(file: Path, error: IOException): TaskError.Failure {
        return TaskError.Failure(message = "$file: не записан — проверьте права на ${file.parent}", cause = error)
    }
}
