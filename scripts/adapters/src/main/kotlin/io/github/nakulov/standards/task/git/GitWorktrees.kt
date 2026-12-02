package io.github.nakulov.standards.task.git

import jakarta.inject.Inject
import java.nio.file.FileSystem

private const val WORKTREE = "worktree "
private const val WORKTREES = ".worktrees"
private const val QUIET = "--quiet"

/**
 * Копии репозитория (worktree): создать, удалить, найти, где открыта ветка, отобрать файлы для копии.
 */
class GitWorktrees
@Inject constructor(
    private val command: GitCommand,
    private val repository: GitRepository,
    private val fileSystem: FileSystem,
) {

    /** Папка, где открыта ветка [branch] — основная или worktree; не открыта — `null`. */
    fun openedAt(branch: String): String? {
        var path: String? = null
        for (line in command.read(args = listOf("worktree", "list", "--porcelain")).lines()) {
            if (line.startsWith(prefix = WORKTREE)) {
                path = line.removePrefix(prefix = WORKTREE)
            } else if (line == "branch refs/heads/$branch") {
                return path
            }
        }
        return null
    }

    /** Временный worktree без ветки на [ref]: в нём `task plan` коммитит, не трогая рабочую папку. */
    fun addWorktree(path: String, ref: String) {
        command.read(args = listOf("worktree", "add", QUIET, "--detach", path, ref))
    }

    fun removeWorktree(path: String) {
        command.read(args = listOf("worktree", "remove", "--force", path))
    }

    /** Копия [path] на новой ветке [name] от [base] без отслеживания. */
    fun addBranchWorktree(
        path: String,
        name: String,
        base: String,
    ) {
        command.read(args = listOf("worktree", "add", QUIET, "--no-track", "-b", name, path, base))
    }

    /** Копия [path] на существующей ветке [name]; есть только в `origin` — создаётся локальная с отслеживанием. */
    fun addWorktreeOn(path: String, name: String) {
        command.read(args = listOf("worktree", "add", QUIET, path, name))
    }

    /** Копия задачи со [slug] — `.worktrees/<slug>` основной папки, и при запуске из другой копии. */
    fun copyPath(slug: String): String {
        return fileSystem.getPath(repository.mainRoot(), WORKTREES, slug)
            .toString()
    }

    /**
     * Неотслеживаемые файлы папки [path], которые игнорирует git и которые подходят под шаблоны файла [listFile] — так
     * отбирает `.worktreeinclude` Claude Code. Шаблоны разбирает git.
     */
    fun includedPaths(path: String, listFile: String): List<String> {
        val listed = command.readLinesIn(
            path,
            args = listOf("ls-files", "--others", "--ignored", "--exclude-from=$listFile"),
        )
        if (listed.isEmpty()) {
            return emptyList()
        }
        val ignoredArgs = listOf("ls-files", "--others", "--ignored", "--exclude-standard", "--")
        return command.readLinesIn(path, args = ignoredArgs + listed)
    }

    /** Папки всех копий репозитория, с основной. */
    fun worktrees(): List<String> {
        return command.read(args = listOf("worktree", "list", "--porcelain"))
            .lines()
            .filter { line -> line.startsWith(prefix = WORKTREE) }
            .map { line -> line.removePrefix(prefix = WORKTREE) }
    }

    /** Копию [path] — на существующую ветку [name]: копия long-ветки отсоединена после `task done` ветки блока. */
    fun switchIn(path: String, name: String) {
        command.readIn(path, args = listOf("switch", QUIET, name))
    }

    fun head(path: String): String {
        return command.readIn(path, args = listOf("rev-parse", "HEAD"))
    }
}
