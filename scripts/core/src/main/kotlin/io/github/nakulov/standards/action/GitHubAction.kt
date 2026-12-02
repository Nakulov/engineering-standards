package io.github.nakulov.standards.action

import io.github.nakulov.standards.lifecycle.Status

/** Действия области GitHub и доски проекта: задачи, PR, карточки. */
sealed interface GitHubAction : Action {

    /** Перевести карточку задачи [issue] в [status]. */
    data class MoveCard(
        val issue: Int,
        val status: Status,
        override val isDestructive: Boolean = false,
    ) : GitHubAction {

        override fun describe(): String {
            return "перевести #$issue в «${status.title}»"
        }

        override fun report(): String {
            return "#$issue → ${status.title}"
        }
    }
}
