package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.action.Decision

/**
 * Общая оболочка решения команды: отказ — строка в stderr и код 1 ([ProgramResult]); иначе — заметки и действия
 * исполнителем. Сбой (код 2) бросают адаптеры, его ловит [TaskLauncher].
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
            executor.execute(actions = decision.actions, isDryRun = false)
        }
    }
}
