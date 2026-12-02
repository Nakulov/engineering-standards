package io.github.nakulov.standards.action

/**
 * Действие команды — данные: что изменить во внешнем мире. Выполняет [ActionExecutor]: после успеха печатает
 * [report], при `--dry-run` — только [describe]. Типы — в sealed-интерфейсе своей области ([GitHubAction]), каждая
 * область — своим файлом и своим обработчиком исполнителя: новый тип не правит общий `when`.
 */
interface Action {

    /** Удаляющее действие — режимы setup спрашивают подтверждение. */
    val isDestructive: Boolean

    /** Что будет сделано — строка `--dry-run`. */
    fun describe(): String

    /** Что сделано — строка после выполнения. */
    fun report(): String
}
