package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status

const val MODE_ISSUE = 221

fun makeSafeAction(): Action {
    return makeMoveCard(isDestructive = false)
}

fun makeDestructiveAction(): Action {
    return makeMoveCard(isDestructive = true)
}

private fun makeMoveCard(isDestructive: Boolean): Action {
    return GitHubAction.MoveCard(
        issue = MODE_ISSUE,
        status = Status.DONE,
        isDestructive = isDestructive,
    )
}
