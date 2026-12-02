package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction

private const val ISSUE_TOKEN = "<N>"
private const val STATUS_TOKEN = "<статус>"

private fun fill(
    template: String,
    issue: Int,
    status: Status,
): String {
    return template.replace(oldValue = ISSUE_TOKEN, newValue = "$issue")
        .replace(oldValue = STATUS_TOKEN, newValue = status.title)
}

/**
 * Строка таблицы переходов: из статусов [from] при условии [isLastPart] (`null` — без условия) — исход. В текстах
 * `<N>` и `<статус>` заменяются номером и текущим статусом задачи.
 */
internal sealed interface TransitionRow {

    val from: Set<Status>
    val isLastPart: Boolean?

    fun toDecision(issue: Int, status: Status): Decision

    /** Перевести в [to]. */
    data class Move(
        override val from: Set<Status>,
        val to: Status,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            return Decision.Proceed(actions = listOf(GitHubAction.MoveCard(issue = issue, status = to)))
        }
    }

    /** Оставить статус, напечатать [note]. */
    data class Stay(
        override val from: Set<Status>,
        val note: String,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            val text = fill(
                note,
                issue,
                status,
            )
            return Decision.Proceed(actions = emptyList(), notes = listOf(text))
        }
    }

    /** Отказать с [text]. */
    data class Refuse(
        override val from: Set<Status>,
        val text: String,
        override val isLastPart: Boolean? = null,
    ) : TransitionRow {

        override fun toDecision(issue: Int, status: Status): Decision {
            val refusal = fill(
                text,
                issue,
                status,
            )
            return Decision.Refused(text = refusal)
        }
    }
}
