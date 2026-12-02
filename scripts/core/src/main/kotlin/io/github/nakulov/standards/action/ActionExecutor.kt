package io.github.nakulov.standards.action

/**
 * Исполнитель действий решения — один на все команды; реализация — в `:adapters`. Не печатает: что напечатать и
 * выполнять ли действие, решает вызывающий.
 */
interface ActionExecutor {

    /** Выполняет [action] во внешнем мире. */
    fun perform(action: Action)
}
