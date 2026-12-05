package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees
import jakarta.inject.Inject
import java.nio.file.FileSystem
import kotlin.io.path.exists
import kotlin.io.path.notExists

private const val INCLUDE_LIST = ".worktreeinclude"
private const val SPECIAL_STARTS = "#!"
private const val PATTERN_CHARS = "*?["

/**
 * Факты копий репозитория для [GitFacts]: список копий, где открыта ветка, папка `.worktrees/<slug>` основной папки
 * и файлы для новой копии по `.worktreeinclude` — так их отбирает Claude Code; шаблоны разбирает git. Список читает
 * [FileFacts]: сбой чтения там уже переведён в сбой `task`.
 */
class WorktreeFacts
@Inject constructor(
    private val repository: GitRepository,
    private val worktrees: GitWorktrees,
    private val commits: GitCommits,
    private val files: FileFacts,
    private val fileSystem: FileSystem,
) {

    fun getWorktrees(): List<String> {
        return worktrees.worktrees()
    }

    /** Папка, где открыта ветка [branch]; нигде — `null`. */
    fun findOpenedAt(branch: String): String? {
        return worktrees.openedAt(branch)
    }

    // Правки ищутся только в своей копии: в чужой папке git status — не про этот репозиторий.
    fun getCopy(slug: String): WorktreeCopy {
        val path = worktrees.copyPath(slug)
        val isPresent = fileSystem.getPath(path)
            .exists()
        val isRegistered = isPresent && path in worktrees.worktrees()
        return WorktreeCopy(
            path = path,
            isPresent = isPresent,
            isRegistered = isRegistered,
            hasChanges = isRegistered && commits.hasChanges(path),
        )
    }

    fun getIncludedFiles(): IncludedFiles {
        val main = repository.mainRoot()
        val list = fileSystem.getPath(main, INCLUDE_LIST)
            .toString()
        val text = files.findFileText(list) ?: return IncludedFiles(paths = emptyList(), missing = emptyList())
        return IncludedFiles(
            paths = worktrees.includedPaths(main, list),
            missing = findMissing(main, text),
        )
    }

    // Строку-путь без шаблона git молча пропускает, если файла нет, — без заметки этого не узнать.
    private fun findMissing(main: String, text: String): List<String> {
        return text.lines()
            .map { line -> line.trim() }
            .filter { line -> isPlainPath(line) }
            .filter { line ->
                fileSystem.getPath(main, line.removeSuffix(suffix = "/"))
                    .notExists()
            }
    }

    private fun isPlainPath(line: String): Boolean {
        return line.isNotEmpty() && line.first() !in SPECIAL_STARTS && line.none { char -> char in PATTERN_CHARS }
    }
}
