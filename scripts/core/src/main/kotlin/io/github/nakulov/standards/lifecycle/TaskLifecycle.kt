package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Decision

private const val ALREADY_IN = "#<N> уже в «<статус>»"
private const val ALREADY_STARTED = "#<N> уже <статус>"
private const val NOT_GROOMED = "#<N> в статусе «<статус>» — сначала груминг"
private const val NOT_LAST_PULL_REQUEST = "#<N> — PR не последний (Part of), статус остаётся"
private const val ALREADY_DONE = "#<N> → <статус>"
private const val STILL_OPEN = "#<N> открыта — не последний PR задачи, статус остаётся"

/**
 * Жизненный цикл задачи — таблица переходов статуса доски по командам `task`. Строка: исходные статусы, условие
 * «PR последний» и исход — перевести, оставить с сообщением или отказать. Машина проверяет переход, а не владеет
 * состоянием: статус — факт на входе. Таблица записана по документам команд в `docs/commands/`.
 */
object TaskLifecycle {

    private val anyStatus = Status.entries.toSet()
    private val groomedRows = listOf(
        TransitionRow.Move(from = setOf(Status.BACKLOG), to = Status.GROOMED),
        TransitionRow.Stay(from = anyStatus - Status.BACKLOG, note = ALREADY_IN),
    )

    private val startRows = listOf(
        TransitionRow.Move(from = setOf(Status.GROOMED), to = Status.IN_PROGRESS),
        TransitionRow.Stay(from = setOf(Status.IN_PROGRESS), note = ALREADY_STARTED),
        TransitionRow.Refuse(from = setOf(Status.BACKLOG, Status.IN_REVIEW, Status.DONE), text = NOT_GROOMED),
    )

    // Ветка задачи уже в origin — правки по ревью её PR: ветка берётся, In review остаётся.
    private val reviewFixRows = listOf(
        TransitionRow.Stay(from = setOf(Status.IN_REVIEW), note = ALREADY_STARTED),
    ) + startRows

    private val pullRequestReadyRows = listOf(
        TransitionRow.Move(
            from = anyStatus,
            to = Status.IN_REVIEW,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = anyStatus,
            note = NOT_LAST_PULL_REQUEST,
            isLastPart = false,
        ),
    )
    private val finalRows = listOf(
        TransitionRow.Move(from = anyStatus, to = Status.IN_REVIEW),
    )
    private val doneRows = listOf(
        TransitionRow.Move(
            from = anyStatus - Status.DONE,
            to = Status.DONE,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = setOf(Status.DONE),
            note = ALREADY_DONE,
            isLastPart = true,
        ),
        TransitionRow.Stay(
            from = anyStatus,
            note = STILL_OPEN,
            isLastPart = false,
        ),
    )

    fun decideOnGroomed(issue: Int, status: Status): Decision {
        return decide(
            rows = groomedRows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    /** [hasBranch] — ветка задачи уже есть в `origin`: In review пускает на неё правки по ревью PR. */
    fun decideOnStart(
        issue: Int,
        status: Status,
        hasBranch: Boolean,
    ): Decision {
        val rows = if (hasBranch) reviewFixRows else startRows
        return decide(
            rows = rows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    /** [isLastPart] — PR закрывает задачу (`Closes`), а не `Part of`. */
    fun decideOnPullRequestReady(
        issue: Int,
        status: Status,
        isLastPart: Boolean,
    ): Decision {
        return decide(
            rows = pullRequestReadyRows,
            issue = issue,
            status = status,
            isLastPart = isLastPart,
        )
    }

    fun decideOnFinal(issue: Int, status: Status): Decision {
        return decide(
            rows = finalRows,
            issue = issue,
            status = status,
            isLastPart = null,
        )
    }

    /** [isLastPart] — задача закрыта: слит её последний PR (`Closes`). */
    fun decideOnDone(
        issue: Int,
        status: Status,
        isLastPart: Boolean,
    ): Decision {
        return decide(
            rows = doneRows,
            issue = issue,
            status = status,
            isLastPart = isLastPart,
        )
    }

    /** [isLastPart] — `null` у команды без условия: её строки условия не имеют. */
    private fun decide(
        rows: List<TransitionRow>,
        issue: Int,
        status: Status,
        isLastPart: Boolean?,
    ): Decision {
        return rows.first { row -> status in row.from && (row.isLastPart == null || row.isLastPart == isLastPart) }
            .toDecision(issue, status)
    }
}
