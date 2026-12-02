package io.github.nakulov.standards.action

import io.github.nakulov.standards.lifecycle.Status

/**
 * Действие команды — данные: что изменить во внешнем мире. Выполняет [ActionExecutor]: после успеха печатает
 * [report], при `--dry-run` — только [describe]. Типы пишутся рядом с решением, которое их создаёт.
 */
sealed interface Action {

    /** Удаляющее действие — режимы setup спрашивают подтверждение. */
    val isDestructive: Boolean

    /** Что будет сделано — строка `--dry-run`. */
    fun describe(): String

    /** Что сделано — строка после выполнения. */
    fun report(): String

    /** Перевести карточку задачи [issue] в [status]. */
    data class MoveCard(
        val issue: Int,
        val status: Status,
        override val isDestructive: Boolean = false,
    ) : Action {

        override fun describe(): String {
            return "перевести #$issue в «${status.title}»"
        }

        override fun report(): String {
            return "#$issue → ${status.title}"
        }
    }
}
