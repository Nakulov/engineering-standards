package io.github.nakulov.standards.lifecycle

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction

const val TASK_NUMBER = 163

fun makeMove(status: Status): Decision {
    return Decision.Proceed(actions = listOf(GitHubAction.MoveCard(issue = TASK_NUMBER, status = status)))
}

fun makeNote(text: String): Decision {
    return Decision.Proceed(actions = emptyList(), notes = listOf(text))
}

fun makeRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}
