package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.GitHubFactSource
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.setup.EnvironmentFacts
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.github.nakulov.standards.task.github.RepositoryPermissionsResponse
import jakarta.inject.Inject
import kotlinx.serialization.serializer

private const val EPIC = "type:epic"
private const val RESEARCH = "type:research"
private const val CLOSES = "Closes"
private const val SCOPES_HEADER = "X-OAuth-Scopes"
private val USER_ARGS = listOf("api", "user", "--include")
private val ADMIN_ARGS = listOf(API, REPOSITORY)

/**
 * Факты GitHub и доски: задача и PR из `gh` и доски. Ошибки адаптеров идут дальше без обёртки: текст `gh` точнее
 * пересказа.
 */
class GitHubFacts
@Inject constructor(
    private val issues: Issues,
    private val pullRequests: PullRequests,
    private val board: Board,
    private val gitHub: GitHub,
) : GitHubFactSource {

    override fun getTask(number: Int): TaskFacts {
        val info = issues.info(number)
        val item = board.item(issue = number, nodeId = issues.nodeId(number))
        return TaskFacts(
            number = number,
            isOpen = info.open,
            isEpic = info.type == EPIC,
            isResearch = info.type == RESEARCH,
            openBlockers = info.openBlockers,
            status = toStatus(issue = number, title = item.status),
        )
    }

    override fun getIssueBody(number: Int): String {
        return issues.body(number)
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

    // Оба факта читаются всегда: что важнее — права или admin, решает ядро.
    override fun getEnvironment(): EnvironmentFacts {
        val headers = gitHub.read(USER_ARGS)
        val repository = GitHubJson.decode(serializer<RepositoryPermissionsResponse>(), gitHub.read(ADMIN_ARGS))
        return EnvironmentFacts(scopes = parseScopes(headers), isAdmin = repository.permissions?.isAdmin == true)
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

    // Заголовок прав — «X-OAuth-Scopes: repo, project», регистр имени у gh разный; заголовка нет — прав нет.
    private fun parseScopes(headers: String): List<String> {
        return headers.lines()
            .firstOrNull { line -> line.startsWith(prefix = SCOPES_HEADER, ignoreCase = true) }
            ?.substringAfter(delimiter = ":")
            ?.split(",")
            ?.map { scope -> scope.trim() }
            .orEmpty()
    }
}
