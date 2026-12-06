package io.github.nakulov.standards.task.git

import jakarta.inject.Inject
import java.nio.file.FileSystem

private const val HEAD = "HEAD"

/**
 * Чтение репозитория: где он лежит, чистый ли, какая ветка открыта, какие файлы в нём.
 */
class GitRepository
@Inject constructor(
    private val command: GitCommand,
    private val fileSystem: FileSystem,
) {

    /** Папка — worktree, а не основной клон: `dev` здесь не переключается. */
    fun isWorktree(): Boolean {
        val dirs = command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-dir", "--git-common-dir"))
            .lines()
        return dirs.first() != dirs.last()
    }

    fun isClean(): Boolean {
        return command.read(args = listOf("status", "--porcelain"))
            .isEmpty()
    }

    /** Корень репозитория — от него ищутся шаблоны задач `.github/ISSUE_TEMPLATE/`. */
    fun root(): String {
        return command.read(args = listOf("rev-parse", "--show-toplevel"))
    }

    fun currentBranch(): String {
        return command.read(args = listOf("branch", "--show-current"))
    }

    /** Общий `.git` — у основной папки и всех её worktree один. */
    fun commonDir(): String {
        return command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir"))
    }

    /** Основная папка проекта — и из worktree: там лежат `plans/done/` и `plans/journal/`. */
    fun mainRoot(): String {
        return fileSystem.getPath(commonDir())
            .parent
            .toString()
    }

    /** В репозитории есть хотя бы один коммит (`HEAD` указывает на коммит, а не на нерождённую ветку). */
    fun hasCommits(): Boolean {
        return command.hasRef(ref = HEAD)
    }

    /** Файлы, добавленные в ветке относительно общего предка с [base]. */
    fun addedPaths(base: String): List<String> {
        return addedPathsIn(branch = HEAD, base = base)
    }

    /** Файлы, добавленные в [branch] — любой ссылке git — относительно общего предка с [base]. */
    fun addedPathsIn(branch: String, base: String): List<String> {
        return command.readLines(args = listOf("diff", "--name-only", "--diff-filter=A", "$base...$branch"))
    }

    /** Отслеживаемые файлы по шаблону [pattern] (`*` проходит и через папки) — по ним `setup` узнаёт язык проекта. */
    fun trackedPaths(pattern: String): List<String> {
        return command.readLines(args = listOf("ls-files", "--", pattern))
    }
}
