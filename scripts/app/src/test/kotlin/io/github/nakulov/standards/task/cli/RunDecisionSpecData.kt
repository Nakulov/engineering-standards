package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status

const val REFUSED_TEXT = "#164 закрыта — откройте задачу или возьмите другую"
const val NOTE = "#164 уже в «In progress» — статус остаётся"
const val DECISION_ISSUE = 164

fun makeRefused(): Decision {
    return Decision.Refused(text = REFUSED_TEXT)
}

fun makeProceedWithNote(): Decision {
    return Decision.Proceed(actions = makeActions(), notes = listOf(NOTE))
}

fun makeActions(): List<Action> {
    return listOf(GitHubAction.MoveCard(issue = DECISION_ISSUE, status = Status.IN_PROGRESS))
}
