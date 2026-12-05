package io.github.nakulov.standards.task.groomed

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.TaskLifecycle

/** Факты `task groomed`: [task] — задача и её статус на доске. */
data class GroomedFacts(
    val task: TaskFacts,
)

/**
 * Груминг закончен: закрытая задача и эпик — отказ; иначе переход по таблице [TaskLifecycle] — из Backlog в Groomed,
 * другой статус остаётся с заметкой.
 */
fun GroomedFacts.decideGroomed(): Decision {
    if (!task.isOpen) return Decision.Refused(text = "#${task.number} закрыта")
    if (task.isEpic) return Decision.Refused(text = "#${task.number} — эпик: в Groomed переводятся его подзадачи")
    return TaskLifecycle.decideOnGroomed(task.number, task.status)
}
