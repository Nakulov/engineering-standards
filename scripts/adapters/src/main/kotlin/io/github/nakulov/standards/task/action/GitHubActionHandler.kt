package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.MilestoneResponse
import io.github.nakulov.standards.task.github.RefResponse
import jakarta.inject.Inject
import kotlinx.serialization.serializer

private const val METHOD = "--method"
private const val FIELD = "-f"
private const val REFS = "$REPOSITORY/git/refs"
private const val POST = "POST"
private const val MILESTONES = "$REPOSITORY/milestones"

/**
 * Выполнение действий области GitHub и доски. Новый тип [GitHubAction] — ветка здесь и случай в спеке; действия шагов
 * над репозиторием — в [RepositorySetupActionHandler], шага «доска» — в [BoardActionHandler], над PR — в
 * [PullRequestActionHandler].
 */
class GitHubActionHandler
@Inject constructor(
    private val issues: Issues,
    private val board: Board,
    private val gitHub: GitHub,
    private val repositorySetup: RepositorySetupActionHandler,
    private val boardSetup: BoardActionHandler,
    private val pullRequest: PullRequestActionHandler,
) {

    /**
     * Итог — ссылка на PR у действий над PR, «#N создана → Backlog» у новой задачи, ссылка на веху у вехи; у остальных
     * — `null`.
     */
    fun perform(action: GitHubAction): String? {
        var result: String? = null
        when (action) {
            is GitHubAction.PullRequestAction -> result = pullRequest.perform(action)
            is GitHubAction.CreateTask -> result = createTask(action)
            is GitHubAction.MoveCard -> moveCard(action)
            is GitHubAction.CreateBranch -> createBranch(action)
            is GitHubAction.SetDefaultBranch -> setDefaultBranch(action)
            is GitHubAction.DeleteBranch -> deleteBranch(action)
            is GitHubAction.EditIssueBody -> issues.editBody(action.issue, action.body)
            is GitHubAction.CreateStage -> result = createStage(action)
            is GitHubAction.RepositorySetupAction -> repositorySetup.perform(action)
            is GitHubAction.BoardAction -> boardSetup.perform(action)
        }
        return result
    }

    // Задача уже создана: сбой доски называет её номер — повтор команды завёл бы вторую.
    private fun createTask(action: GitHubAction.CreateTask): String {
        val issue = issues.create(
            title = action.title,
            body = action.body,
            label = action.label,
            parent = action.parent,
            blockedBy = action.blockedBy,
        )
        try {
            addToBacklog(issue)
        } catch (error: TaskError) {
            throw TaskError.Failure(
                message = "#$issue создана, но не в ${Status.BACKLOG.title}: ${error.message}; поставьте на доску " +
                    "вручную, команду не повторяйте",
                cause = error,
            )
        }
        return "#$issue создана → ${Status.BACKLOG.title}"
    }

    private fun addToBacklog(issue: Int) {
        val item = board.add(
            issue = issue,
            databaseId = issues.databaseId(issue),
            nodeId = issues.nodeId(issue),
        )
        if (item.status != Status.BACKLOG.title) {
            board.move(item, status = Status.BACKLOG.title)
        }
    }

    private fun moveCard(action: GitHubAction.MoveCard) {
        val item = board.item(issue = action.issue, nodeId = issues.nodeId(action.issue))
        board.move(item, status = action.status.title)
    }

    // sha ветки-источника читает обработчик: решению шага нужно имя ветки, а не её коммит.
    private fun createBranch(action: GitHubAction.CreateBranch) {
        val ref = GitHubJson.decode(
            serializer<RefResponse>(),
            gitHub.read(listOf(API, "$REPOSITORY/git/ref/heads/${action.from}")),
        )
        gitHub.write(
            listOf(
                API,
                METHOD,
                POST,
                REFS,
                FIELD,
                "ref=refs/heads/${action.name}",
                FIELD,
                "sha=${ref.target.sha}",
            ),
        )
    }

    private fun createStage(action: GitHubAction.CreateStage): String {
        val due = action.due?.let { date -> listOf(FIELD, "due_on=${date}T00:00:00Z") }
            .orEmpty()
        val fields = listOf(
            FIELD,
            "title=${action.title}",
            FIELD,
            "description=${action.description}",
        ) + due
        val create = listOf(
            API,
            METHOD,
            POST,
            MILESTONES,
        )
        val milestone = GitHubJson.decode(serializer<MilestoneResponse>(), gitHub.write(create + fields))
        return milestone.url
    }

    private fun setDefaultBranch(action: GitHubAction.SetDefaultBranch) {
        gitHub.write(
            listOf(
                API,
                METHOD,
                "PATCH",
                REPOSITORY,
                FIELD,
                "default_branch=${action.name}",
            ),
        )
    }

    private fun deleteBranch(action: GitHubAction.DeleteBranch) {
        gitHub.write(
            listOf(
                API,
                METHOD,
                "DELETE",
                "$REFS/heads/${action.name}",
            ),
        )
    }
}
