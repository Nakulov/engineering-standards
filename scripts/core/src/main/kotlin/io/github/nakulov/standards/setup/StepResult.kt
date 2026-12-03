package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action

/**
 * Решение шага `setup` за один проход: [area] — что сверяется, [actions] — что изменить, [messages] — строки без
 * действия. Строки отчёта собирают расширения ниже — формат `[статус] область: текст` в одном месте.
 */
data class StepResult(
    val area: String,
    val actions: List<Action>,
    val messages: List<StepMessage>,
)

/** Строка действия: [text] — `report()` после выполнения или `describe()` вместо него. */
fun StepResult.toActionLine(status: ActionStatus, text: String): String {
    return formatLine(label = status.label, text = text)
}

fun StepResult.toMessageLine(message: StepMessage): String {
    return formatLine(label = message.kind.label, text = message.text)
}

/** Строка шага, у которого за все проходы не было ни одной строки. */
fun StepResult.toOkLine(): String {
    return "[ok] $area"
}

private fun StepResult.formatLine(label: String, text: String): String {
    return "[$label] $area: $text"
}
