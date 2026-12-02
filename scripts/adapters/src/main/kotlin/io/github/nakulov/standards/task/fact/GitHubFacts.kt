package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.GitHubFactSource
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import jakarta.inject.Inject

private const val EPIC = "type:epic"
private const val CLOSES = "Closes"

/**
 * Факты GitHub и доски: задача и PR из `gh` и доски. Ошибки адаптеров идут дальше без обёртки: текст `gh` точнее
 * пересказа.
 */
class GitHubFacts
@Inject constructor(
    private val issues: Issues,
    private val pullRequests: PullRequests,
    private val board: Board,
) : GitHubFactSource {

    override fun getTask(number: Int): TaskFacts {
        val info = issues.info(number)
        val item = board.item(issue = number, nodeId = issues.nodeId(number))
        return TaskFacts(
            number = number,
            isOpen = info.open,
            isEpic = info.type == EPIC,
            openBlockers = info.openBlockers,
            status = toStatus(issue = number, title = item.status),
        )
    }

    override fun findPullRequest(branch: String): PullRequestFacts? {
        val pullRequest = issues.pullRequest(branch) ?: return null
        return PullRequestFacts(
            number = pullRequest.number,
            isMerged = pullRequest.merged,
            isClosingIssue = pullRequests.link(head = branch)
                .startsWith(prefix = CLOSES),
        )
    }

    // Статус не по стандарту — поломка настройки доски, а не ветка решения: одно сообщение на все команды.
    private fun toStatus(issue: Int, title: String): Status {
        val status = Status.entries
            .firstOrNull { entry -> entry.title == title }
        if (status != null) return status
        val standard = Board.STATUSES
            .joinToString(separator = ", ")
        throw TaskError.Failure(message = "на доске у #$issue статус «$title» — статусы по стандарту: $standard")
    }
}
