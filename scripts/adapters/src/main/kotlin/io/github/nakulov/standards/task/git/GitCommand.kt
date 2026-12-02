package io.github.nakulov.standards.task.git

import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import io.github.nakulov.standards.task.shell.ShellResult
import jakarta.inject.Inject

private const val GIT = "git"
private const val IN_DIRECTORY = "-C"

/**
 * Запуск `git` для частей git: ошибка — [TaskError.Failure] с именем команды и первой строкой stderr.
 */
class GitCommand
@Inject constructor(
    private val shell: Shell,
) {

    /** Вывод `git [args]` без пробелов по краям; код не 0 — [TaskError.Failure]. */
    fun read(args: List<String>): String {
        return output(args, result = execute(args))
    }

    /** `git -C [path]`: ошибка называет команду, а не `-C`. */
    fun readIn(path: String, args: List<String>): String {
        return output(args, result = execute(args = listOf(IN_DIRECTORY, path) + args))
    }

    /** Непустые строки вывода [read]. */
    fun readLines(args: List<String>): List<String> {
        return lines(text = read(args))
    }

    /** Непустые строки вывода [readIn]. */
    fun readLinesIn(path: String, args: List<String>): List<String> {
        return lines(text = readIn(path, args))
    }

    /** Результат как есть — для команд, у которых код не 0 — ответ, а не сбой. */
    fun execute(args: List<String>): ShellResult {
        return shell.run(command = listOf(GIT) + args)
    }

    fun hasRef(ref: String): Boolean {
        return execute(args = listOf("rev-parse", "--verify", "--quiet", ref)).code == 0
    }

    private fun output(args: List<String>, result: ShellResult): String {
        if (result.code != 0) {
            val reason = result.err
                .trim()
                .lineSequence()
                .first()
            throw TaskError.Failure(message = "$GIT ${args.first()}: $reason")
        }
        return result.out
            .trim()
    }

    private fun lines(text: String): List<String> {
        return text.lines()
            .filter { line -> line.isNotBlank() }
    }
}
