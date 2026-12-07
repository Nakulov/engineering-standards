package io.github.nakulov.standards.task.board

import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.BoardItemDto
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.GraphqlResponse
import io.github.nakulov.standards.task.github.IssueItemsDto
import io.github.nakulov.standards.task.github.ItemNodeDto
import io.github.nakulov.standards.task.github.ProjectRefDto
import io.github.nakulov.standards.task.github.ProjectsDto
import io.github.nakulov.standards.task.github.RepositoryNameResponse
import io.github.nakulov.standards.task.github.readGraphqlPages
import io.github.nakulov.standards.task.pause.Pause
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer

private const val VISIBILITY_CHECKS = 3
private const val VISIBILITY_PAUSE_MS = 2000L
private const val PROJECTS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
    "repository(owner:\$owner,name:\$name){projectsV2(first:20,after:\$endCursor){nodes{number " +
    "owner{__typename ... on User{login} ... on Organization{login}}} pageInfo{hasNextPage endCursor}}}}"
private const val ORGANIZATION = "Organization"
private const val ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
    "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
    "... on ProjectV2SingleSelectField{id options{id name color description}}}} " +
    "fieldValueByName(name:\"Status\"){... on ProjectV2ItemFieldSingleSelectValue{name}}} " +
    "pageInfo{hasNextPage endCursor}}}}}"
private val ITEM_PAGES = ListSerializer(GraphqlResponse.serializer(IssueItemsDto.serializer()))
private val PROJECT_PAGES = ListSerializer(GraphqlResponse.serializer(ProjectsDto.serializer()))
private val NODE_PAGES = ListSerializer(ListSerializer(ItemNodeDto.serializer()))

/**
 * Доска задачи. Поле Status и его варианты ищутся по именам из стандарта, id нигде не хранятся. Доска новой задачи —
 * единственная доска, связанная с репозиторием.
 */
class Board
@Inject constructor(
    private val gitHub: GitHub,
    private val pause: Pause,
) {

    companion object {

        val STATUSES = Status.entries.map { status -> status.title }
    }

    /** Элемент задачи [issue] с глобальным id [nodeId]; задача должна быть ровно на одной доске. */
    fun item(issue: Int, nodeId: String): BoardItem {
        val pages = GitHubJson.decode(ITEM_PAGES, gitHub.readGraphqlPages(ITEMS_QUERY, mapOf("id" to nodeId)))
        val items = pages.flatMap { page ->
            page.data
                .node
                .projectItems
                .nodes
        }
        if (items.size != 1) {
            val reason = if (items.isEmpty()) "не на доске — добавьте её на доску проекта" else "на нескольких досках"
            throw TaskError.Refusal(message = "#$issue $reason")
        }
        return toBoardItem(items.first())
    }

    private fun toBoardItem(item: BoardItemDto): BoardItem {
        val field = item.project.field
        val options = field?.options
            .orEmpty()
            .associate { option -> option.name to option.id.orEmpty() }
        return BoardItem(
            id = item.id,
            projectId = item.project.id,
            fieldId = field?.id.orEmpty(),
            status = item.status?.name.orEmpty(),
            options = options,
        )
    }

    /**
     * Добавить задачу на доску репозитория через REST — GraphQL-добавление оставляло элемент невидимым в списке доски —
     * и убедиться, что она видна в списке. Задача уже на доске (автодобавление подзадач) — не ошибка.
     */
    fun add(
        issue: Int,
        databaseId: String,
        nodeId: String,
    ): BoardItem {
        val items = itemsPath()
        val addError = try {
            gitHub.write(args = listOf("api", "--method", "POST", items, "-f", "type=Issue", "-F", "id=$databaseId"))
            null
        } catch (error: TaskError.Failure) {
            error
        }
        val item = try {
            item(issue, nodeId)
        } catch (refusal: TaskError.Refusal) {
            throw addError ?: refusal
        }
        if (!isVisible(items, itemId = item.id)) {
            throw TaskError.Failure(message = "#$issue добавлена, но не видна в списке доски — проверьте доску вручную")
        }
        return item
    }

    fun move(item: BoardItem, status: String) {
        val standard = STATUSES.joinToString(separator = ", ")
        val option = item.options[status]
            ?: throw TaskError.Failure(message = "на доске нет статуса «$status» — статусы по стандарту: $standard")
        gitHub.write(
            args = listOf(
                "project",
                "item-edit",
                "--id",
                item.id,
                "--project-id",
                item.projectId,
                "--field-id",
                item.fieldId,
                "--single-select-option-id",
                option,
            ),
        )
    }

    private fun itemsPath(): String {
        val repository = GitHubJson.decode(
            RepositoryNameResponse.serializer(),
            gitHub.read(
                listOf(
                    "repo",
                    "view",
                    "--json",
                    "owner,name",
                ),
            ),
        )
        val project = readProject(repository)
        val kind = if (project.owner.typename == ORGANIZATION) "orgs" else "users"
        return "$kind/${project.owner.login}/projectsV2/${project.number}/items"
    }

    private fun readProject(repository: RepositoryNameResponse): ProjectRefDto {
        val variables = mapOf("owner" to repository.owner.login, "name" to repository.name)
        val pages = GitHubJson.decode(PROJECT_PAGES, gitHub.readGraphqlPages(PROJECTS_QUERY, variables))
        val projects = pages.flatMap { page ->
            page.data
                .repository
                .projects
                .nodes
        }
        if (projects.size != 1) {
            val reason = if (projects.isEmpty()) "нет связанной доски" else "несколько связанных досок"
            throw TaskError.Refusal(message = "у репозитория $reason — свяжите с репозиторием одну доску")
        }
        return projects.first()
    }

    private fun isVisible(items: String, itemId: String): Boolean {
        repeat(times = VISIBILITY_CHECKS) { attempt ->
            if (itemId in readNodeIds(items)) {
                return true
            }
            if (attempt < VISIBILITY_CHECKS - 1) {
                pause.sleep(VISIBILITY_PAUSE_MS)
            }
        }
        return false
    }

    private fun readNodeIds(items: String): List<String> {
        return GitHubJson.decode(NODE_PAGES, gitHub.readPages(items))
            .flatten()
            .map { node -> node.id }
    }
}
