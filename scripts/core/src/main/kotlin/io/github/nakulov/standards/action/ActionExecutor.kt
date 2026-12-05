package io.github.nakulov.standards.action

/**
 * Исполнитель действий решения — один на все команды; реализация — в `:adapters`. Не печатает: что напечатать и
 * выполнять ли действие, решает вызывающий.
 */
interface ActionExecutor {

    /**
     * Выполняет [action] во внешнем мире. Итог — строка, которую внешний мир даёт только после выполнения (ссылка на
     * новый PR); нет — `null`.
     */
    fun perform(action: Action): String?
}
