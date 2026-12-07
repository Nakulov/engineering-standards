package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer

private const val OPEN = "OPEN"
private const val BLOCKER_OPEN = "open"
private const val TYPE_PREFIX = "type:"
private val BLOCKER_PAGES = ListSerializer(ListSerializer(BlockerDto.serializer()))
private const val MERGED = "MERGED"
private const val NO_PR = "no pull requests found"

/**
 * Чтение задач и PR текущего репозитория через `gh` (`{owner}/{repo}` подставляет сам `gh`).
 */
class Issues
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun info(number: Int): IssueInfo {
        val issue = GitHubJson.decode(
            IssueStateResponse.serializer(),
            gitHub.read(viewArgs(number, fields = "state,labels")),
        )
        val pages = gitHub.readPages(path = "repos/{owner}/{repo}/issues/$number/dependencies/blocked_by")
        val blockers = GitHubJson.decode(BLOCKER_PAGES, pages)
            .flatten()
            .filter { blocker -> blocker.state == BLOCKER_OPEN }
            .map { blocker -> blocker.number }
        val type = issue.labels
            .map { label -> label.name }
            .firstOrNull { name -> name.startsWith(prefix = TYPE_PREFIX) }
        return IssueInfo(
            number = number,
            open = issue.state == OPEN,
            type = type,
            openBlockers = blockers,
        )
    }

    /**
     * Новая задача с меткой типа: `gh issue create --template` нельзя сочетать с готовым телом, поэтому метка ставится
     * явно. Возвращает номер задачи.
     */
    fun create(
        title: String,
        body: String,
        label: String,
        parent: Int?,
        blockedBy: List<Int>,
    ): Int {
        val parentLink = if (parent == null) emptyList() else listOf("--parent", "$parent")
        val blockers = blockedBy.joinToString(separator = ",")
        val blockerLinks = if (blockedBy.isEmpty()) emptyList() else listOf("--blocked-by", blockers)
        val args = listOf("issue", "create", "--title", title, "--body", body, "--label", label)
        val url = gitHub.write(args = args + parentLink + blockerLinks)
        return url.lines()
            .last()
            .substringAfterLast(delimiter = "/")
            .toInt()
    }

    /** Числовой id задачи — для REST-добавления на доску. */
    fun databaseId(number: Int): String {
        val issue = GitHubJson.decode(
            IssueIdResponse.serializer(),
            gitHub.read(listOf("api", "repos/{owner}/{repo}/issues/$number")),
        )
        return issue.id.toString()
    }

    /** Глобальный id задачи — для GraphQL-запросов доски. */
    fun nodeId(number: Int): String {
        val issue = GitHubJson.decode(
            NodeIdDto.serializer(),
            gitHub.read(viewArgs(number, fields = "id")),
        )
        return issue.id
    }

    /** Тело задачи — для частей плана. */
    fun body(number: Int): String {
        val issue = GitHubJson.decode(
            IssueBodyResponse.serializer(),
            gitHub.read(viewArgs(number, fields = "body")),
        )
        return issue.body.trim()
    }

    fun editBody(number: Int, body: String) {
        gitHub.write(args = listOf("issue", "edit", "$number", "--body", body))
    }

    /** Последний PR ветки или `null`, если PR нет. */
    fun pullRequest(branch: String): PullRequest? {
        val text = readPullRequest(branch) ?: return null
        val pullRequest = GitHubJson.decode(PullRequestStateResponse.serializer(), text)
        return PullRequest(number = pullRequest.number, merged = pullRequest.state == MERGED)
    }

    private fun readPullRequest(branch: String): String? {
        val args = listOf(
            "pr",
            "view",
            branch,
            "--json",
            "number,state",
        )
        return try {
            gitHub.read(args)
        } catch (error: TaskError.Failure) {
            if (NO_PR !in error.message.orEmpty()) throw error
            null
        }
    }

    private fun viewArgs(number: Int, fields: String): List<String> {
        return listOf(
            "issue",
            "view",
            "$number",
            "--json",
            fields,
        )
    }
}
