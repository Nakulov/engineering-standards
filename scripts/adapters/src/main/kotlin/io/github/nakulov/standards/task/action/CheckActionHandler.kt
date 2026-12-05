package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import jakarta.inject.Inject

private const val SHELL = "sh"
private const val COMMAND_FLAG = "-c"

/**
 * Выполнение действий области проверок. Проверка не прошла — [TaskError.Refusal] (код 1): процесс не пускает PR, это
 * не сбой программы; в тексте — последняя непустая строка вывода, полный вывод — запуском команды вручную.
 */
class CheckActionHandler
@Inject constructor(
    private val shell: Shell,
) {

    fun perform(action: CheckAction) {
        when (action) {
            is CheckAction.RunCheck -> runCheck(action)
        }
    }

    private fun runCheck(action: CheckAction.RunCheck) {
        val result = shell.run(
            listOf(
                SHELL,
                COMMAND_FLAG,
                action.command,
            ),
        )
        if (result.code == 0) return
        val tail = (result.out + result.err).lines()
            .lastOrNull { line -> line.isNotBlank() }
            .orEmpty()
        throw TaskError.Refusal(message = "проверка «${action.command}» не прошла — исправьте: $tail")
    }
}
