package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.action.Decision

/**
 * Общая оболочка решения команды: отказ — строка в stderr и код 1 ([ProgramResult]); иначе — заметки, затем действия
 * по порядку: исполнитель выполняет, оболочка печатает `report()` и итог действия, если он есть. Сбой (код 2) бросают
 * адаптеры, его ловит [TaskLauncher]: выполнение останавливается на упавшем действии, отката нет — повтор команды
 * заново читает факты.
 */
fun runDecision(
    decision: Decision,
    executor: ActionExecutor,
    console: Console,
) {
    when (decision) {
        is Decision.Refused -> {
            console.error(decision.text)
            throw ProgramResult(statusCode = 1)
        }

        is Decision.Proceed -> {
            decision.notes.forEach { note -> console.line(note) }
            decision.actions.forEach { action ->
                performAction(
                    action,
                    executor,
                    console,
                )
            }
        }
    }
}

// Итог — строкой после report(): ссылку на новый PR внешний мир даёт только после выполнения.
private fun performAction(
    action: Action,
    executor: ActionExecutor,
    console: Console,
) {
    val result = executor.perform(action)
    console.line(action.report())
    result?.let { line -> console.line(line) }
}
