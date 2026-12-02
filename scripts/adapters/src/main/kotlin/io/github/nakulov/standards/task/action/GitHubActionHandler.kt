package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.github.Issues
import jakarta.inject.Inject

/** Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке. */
class GitHubActionHandler
@Inject constructor(
    private val issues: Issues,
    private val board: Board,
) {

    fun perform(action: GitHubAction) {
        when (action) {
            is GitHubAction.MoveCard -> moveCard(action)
        }
    }

    private fun moveCard(action: GitHubAction.MoveCard) {
        val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
        board.move(item, status = action.status.title)
    }
}
