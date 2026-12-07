package io.github.nakulov.standards.task.board

import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.ItemNodeDto
import io.github.nakulov.standards.task.pause.Pause
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer

private const val VISIBILITY_CHECKS = 3
private const val VISIBILITY_PAUSE_MS = 2000L
private const val ITEM_IDS = 3
private const val TAB = "\t"
private const val OPTION_SEPARATOR = "="
private const val REPO_JQ = ".owner.login + \"\\t\" + .name"
private const val PROJECTS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
    "repository(owner:\$owner,name:\$name){projectsV2(first:20,after:\$endCursor){nodes{number " +
    "owner{__typename ... on User{login} ... on Organization{login}}} pageInfo{hasNextPage endCursor}}}}"
private const val PROJECTS_JQ = ".data.repository.projectsV2.nodes[] | [(if .owner.__typename == " +
    "\"Organization\" then \"orgs\" else \"users\" end) + \"/\" + .owner.login, (.number | tostring)] | @tsv"
private const val ITEMS_QUERY = "query(\$id:ID!,\$endCursor:String){node(id:\$id){... on Issue{" +
    "projectItems(first:50,after:\$endCursor){nodes{id project{id field(name:\"Status\"){" +
    "... on ProjectV2SingleSelectField{id options{id name}}}} fieldValueByName(name:\"Status\"){" +
    "... on ProjectV2ItemFieldSingleSelectValue{name}}} pageInfo{hasNextPage endCursor}}}}}"
private const val ITEMS_JQ = ".data.node.projectItems.nodes[] | [.id, .project.id, .project.field.id, " +
    "(.fieldValueByName.name // \"\"), ([.project.field.options[] | .name + \"=\" + .id] | join(\";\"))] | @tsv"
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
        val rows = gitHub.listGraphql(query = ITEMS_QUERY, jq = ITEMS_JQ, variables = mapOf("id" to nodeId))
        if (rows.size != 1) {
            val reason = if (rows.isEmpty()) "не на доске — добавьте её на доску проекта" else "на нескольких досках"
            throw TaskError.Refusal(message = "#$issue $reason")
        }
        val fields = rows.first()
            .split(TAB)
        val (id, projectId, fieldId) = fields.take(n = ITEM_IDS)
        val (status, options) = fields.drop(n = ITEM_IDS)
        return BoardItem(
            id = id,
            projectId = projectId,
            fieldId = fieldId,
            status = status,
            options = parseOptions(text = options),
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
        val repository = gitHub.read(args = listOf("repo", "view", "--json", "owner,name", "--jq", REPO_JQ))
        val (owner, name) = repository.split(TAB)
        val rows = gitHub.listGraphql(
            query = PROJECTS_QUERY,
            jq = PROJECTS_JQ,
            variables = mapOf("owner" to owner, "name" to name),
        )
        if (rows.size != 1) {
            val reason = if (rows.isEmpty()) "нет связанной доски" else "несколько связанных досок"
            throw TaskError.Refusal(message = "у репозитория $reason — свяжите с репозиторием одну доску")
        }
        val (ownerPath, number) = rows.first()
            .split(TAB)
        return "$ownerPath/projectsV2/$number/items"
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

    private fun parseOptions(text: String): Map<String, String> {
        return text.split(";")
            .associate { option ->
                option.substringBefore(OPTION_SEPARATOR) to option.substringAfter(OPTION_SEPARATOR)
            }
    }
}
