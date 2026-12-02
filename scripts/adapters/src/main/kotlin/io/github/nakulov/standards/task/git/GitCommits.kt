package io.github.nakulov.standards.task.git

import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import java.nio.file.FileSystem
import kotlin.io.path.exists

private const val NUL = '\u0000'
private const val STATUS_PREFIX = 3
private const val RENAMED = 'R'
private const val COPIED = 'C'
private const val FROM_ROOT = ":/"
private const val QUIET = "--quiet"

/**
 * Изменения рабочей папки и коммиты: что изменено, коммит путей, первый коммит, удаление с коммитом.
 */
class GitCommits
@Inject constructor(
    private val command: GitCommand,
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
) {

    /** Первый коммит пустого репозитория — в ветку [branch], только [paths]. */
    fun firstCommit(
        branch: String,
        message: String,
        paths: List<String>,
    ) {
        command.read(args = listOf("symbolic-ref", "HEAD", "refs/heads/$branch"))
        command.read(args = listOf("add", "--") + paths)
        command.read(args = listOf("commit", QUIET, "--message", message))
    }

    /**
     * Изменённые пути рабочей папки: изменённые, удалённые, новые; переименование — двумя путями: старый удалён,
     * новый добавлен. Вывод не обрезается: пробел в начале — часть статуса.
     */
    fun changedPaths(): List<String> {
        val result = command.execute(
            args = listOf("status", "--porcelain", "-z", "--no-renames", "--untracked-files=all"),
        )
        if (result.code != 0) {
            val reason = result.err
                .trim()
                .lineSequence()
                .first()
            throw TaskError.Failure(message = "git status: $reason")
        }
        val entries = result.out
            .split(NUL)
            .filter { entry -> entry.isNotEmpty() }
        val paths = mutableListOf<String>()
        var index = 0
        while (index < entries.size) {
            val entry = entries[index]
            paths += entry.substring(startIndex = STATUS_PREFIX)
            index += if (entry.first() == RENAMED || entry.first() == COPIED) 2 else 1
        }
        return paths
    }

    /**
     * Коммит только [paths] с сообщением из [messageFile]: чужое из индекса в коммит не попадает. Пути — от корня
     * репозитория (`:/`, как в `git status --porcelain`): команда работает и из подпапки. В индекс добавляются только
     * пути, которые есть в рабочей папке; удалённые (и через `git rm`) коммит берёт сам.
     */
    fun commitPaths(paths: List<String>, messageFile: String) {
        val root = fileSystem.getPath(repository.root())
        val present = paths.filter { path ->
            root.resolve(path)
                .exists()
        }
        if (present.isNotEmpty()) {
            command.read(args = listOf("add", "--") + fromRoot(paths = present))
        }
        command.read(args = listOf("commit", QUIET, "--file", messageFile, "--") + fromRoot(paths))
    }

    /** Удалить [paths] из ветки и закоммитить с [message]. */
    fun removeAndCommit(paths: List<String>, message: String) {
        command.read(args = listOf("rm", QUIET, "--") + paths)
        command.read(args = listOf("commit", QUIET, "--message", message))
    }

    fun commitAll(path: String, message: String) {
        command.readIn(path, args = listOf("add", "--all"))
        command.readIn(path, args = listOf("commit", QUIET, "--message", message))
    }

    fun hasChanges(path: String): Boolean {
        return command.readIn(path, args = listOf("status", "--porcelain"))
            .isNotEmpty()
    }

    private fun fromRoot(paths: List<String>): List<String> {
        return paths.map { path -> "$FROM_ROOT$path" }
    }
}
