package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRepository
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.name

/**
 * Уборка планов из ветки — [GitAction.ArchivePlans]: копия в папку готовых планов, затем коммит удаления. Вызывает
 * [GitActionHandler].
 */
class ArchivePlansHandler
@Inject constructor(
    private val commits: GitCommits,
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
) {

    // Копия — до коммита: сбой копирования оставляет план в ветке, повтор task pr копирует заново.
    fun perform(action: GitAction.ArchivePlans) {
        val root = fileSystem.getPath(repository.root())
        val done = fileSystem.getPath(action.doneFolder)
        action.paths.forEach { path -> copyToDone(root.resolve(path), done) }
        commits.removeAndCommit(action.paths, action.message)
    }

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun copyToDone(source: Path, done: Path) {
        try {
            done.createDirectories()
            source.copyTo(done.resolve(source.name), overwrite = true)
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$source: не скопирован в $done", cause = error)
        }
    }
}
