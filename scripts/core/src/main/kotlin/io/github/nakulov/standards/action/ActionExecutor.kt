package io.github.nakulov.standards.action

/**
 * Исполнитель действий решения — один на все команды; реализация — в `:adapters`.
 */
interface ActionExecutor {

    /** Выполняет [actions] по порядку и печатает `report()` каждого; [isDryRun] — только печатает `describe()`. */
    fun execute(actions: List<Action>, isDryRun: Boolean)
}
