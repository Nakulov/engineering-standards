package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.action.StatusOption
import io.github.nakulov.standards.fact.BoardSetupFactSource
import io.github.nakulov.standards.setup.BoardFacts
import io.github.nakulov.standards.setup.BoardTemplate
import io.github.nakulov.standards.setup.BoardTemplateAddress
import io.github.nakulov.standards.setup.LinkedBoard
import io.github.nakulov.standards.setup.OwnerBoard
import io.github.nakulov.standards.setup.StatusField
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.BoardOwnerDto
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.GraphqlResponse
import io.github.nakulov.standards.task.github.LinkedBoardDto
import io.github.nakulov.standards.task.github.NodesDto
import io.github.nakulov.standards.task.github.OwnerBoardDto
import io.github.nakulov.standards.task.github.OwnerDataDto
import io.github.nakulov.standards.task.github.RepositoryBoardsDto
import io.github.nakulov.standards.task.github.StatusFieldDto
import io.github.nakulov.standards.task.github.StatusOptionDto
import io.github.nakulov.standards.task.github.TemplateOwnerDto
import io.github.nakulov.standards.task.github.WorkflowDto
import io.github.nakulov.standards.task.github.readGraphqlPages
import jakarta.inject.Inject
import kotlinx.serialization.builtins.ListSerializer
import java.io.IOException
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val BOARD_TEMPLATE = "templates/github/board.yml"
private const val NOT_INSTALLED = "нет в установке task — переустановите"
private const val GRAPHQL = "graphql"
private const val FIELD = "-f"
private const val OWNER = "owner"
private const val REPOSITORY_BOARDS_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
    "repository(owner:\$owner,name:\$name){id name owner{id} projectsV2(first:20,after:\$endCursor){nodes{id url " +
    "field(name:\"Status\"){... on ProjectV2SingleSelectField{id options{id name color description}}} " +
    "workflows(first:50){nodes{name enabled}}} pageInfo{hasNextPage endCursor}}}}"
private const val TEMPLATE_QUERY = "query(\$owner:String!,\$number:Int!){repositoryOwner(login:\$owner){" +
    "... on ProjectV2Owner{projectV2(number:\$number){id workflows(first:50){nodes{name enabled}}}}}}"
private const val OWNER_BOARDS_QUERY = "query(\$owner:String!,\$endCursor:String){repositoryOwner(login:\$owner){" +
    "... on ProjectV2Owner{projectsV2(first:50,after:\$endCursor){nodes{id title url items{totalCount} " +
    "repositories{totalCount}} pageInfo{hasNextPage endCursor}}}}}"
private val REPOSITORY_VARIABLES = mapOf(OWNER to "{owner}", "name" to "{repo}")
private val OWNER_VARIABLES = mapOf(OWNER to "{owner}")
private val REPOSITORY_BOARDS_PAGES = ListSerializer(GraphqlResponse.serializer(RepositoryBoardsDto.serializer()))
private val TEMPLATE_RESPONSE = GraphqlResponse.serializer(OwnerDataDto.serializer(TemplateOwnerDto.serializer()))
private val OWNER_BOARDS_PAGES = ListSerializer(
    GraphqlResponse.serializer(OwnerDataDto.serializer(BoardOwnerDto.serializer())),
)

/**
 * Факты шага `setup` «доска»: `gh api graphql` с разбором по DTO. Доски владельца читаются, только когда связанных нет,
 * и все — без `query:`: поиск идёт через индекс, и копия прошлого прохода могла в него ещё не попасть. Ошибки `gh` и
 * ответ не по DTO идут дальше без обёртки, как в [RepositorySetupFacts].
 */
class BoardSetupFacts
@Inject constructor(
    private val gitHub: GitHub,
    private val launch: Launch,
) : BoardSetupFactSource {

    // Шаблон — до запросов к GitHub: сломанная установка падает сразу, без лишних вызовов `gh`.
    override fun getBoard(): BoardFacts {
        val address = BoardFacts.parseBoardTemplate(text = readBoardTemplate(), file = BOARD_TEMPLATE)
        val pages = GitHubJson.decode(
            REPOSITORY_BOARDS_PAGES,
            gitHub.readGraphqlPages(REPOSITORY_BOARDS_QUERY, REPOSITORY_VARIABLES),
        )
        val repository = pages.first()
            .data
            .repository
        val linked = pages.flatMap { page ->
            page.data
                .repository
                .boards
                .nodes
        }
            .map { board -> toLinkedBoard(board) }
        val template = readTemplate(address)
        return BoardFacts(
            repositoryId = repository.id,
            ownerId = repository.owner
                .id,
            repositoryName = repository.name,
            linked = linked,
            owned = if (linked.isEmpty()) readOwnerBoards() else emptyList(),
            template = template,
        )
    }

    // Доски-шаблона с таким номером нет или к ней нет доступа — GitHub отвечает null: копию не из чего создать.
    private fun readTemplate(address: BoardTemplateAddress): BoardTemplate {
        val args = listOf(
            API,
            GRAPHQL,
            FIELD,
            "query=$TEMPLATE_QUERY",
            FIELD,
            "$OWNER=${address.owner}",
            "-F",
            "number=${address.number}",
        )
        val board = GitHubJson.decode(TEMPLATE_RESPONSE, gitHub.read(args))
            .data
            .repositoryOwner
            ?.board
            ?: throw TaskError.Failure(
                message = "доска-шаблон ${address.owner}/${address.number} из $BOARD_TEMPLATE не найдена " +
                    "или недоступна",
            )
        return BoardTemplate(id = board.id, enabledWorkflows = toEnabledNames(board.workflows))
    }

    private fun readOwnerBoards(): List<OwnerBoard> {
        val pages = GitHubJson.decode(
            OWNER_BOARDS_PAGES,
            gitHub.readGraphqlPages(OWNER_BOARDS_QUERY, OWNER_VARIABLES),
        )
        return pages.flatMap { page ->
            page.data
                .repositoryOwner
                ?.boards
                ?.nodes
                .orEmpty()
        }
            .map { board -> toOwnerBoard(board) }
    }

    private fun toLinkedBoard(board: LinkedBoardDto): LinkedBoard {
        return LinkedBoard(
            id = board.id,
            url = board.url,
            enabledWorkflows = toEnabledNames(board.workflows),
            statusField = toStatusField(board.field),
        )
    }

    // Поле Status не одиночного выбора приходит пустым объектом — для доски это то же, что «нет поля Status».
    private fun toStatusField(field: StatusFieldDto?): StatusField? {
        if (field == null) return null
        val id = field.id ?: return null
        return StatusField(
            id = id,
            options = field.options
                .map { option -> toStatusOption(option) },
        )
    }

    private fun toStatusOption(option: StatusOptionDto): StatusOption {
        return StatusOption(
            name = option.name,
            color = option.color,
            description = option.description,
            id = option.id,
        )
    }

    private fun toEnabledNames(workflows: NodesDto<WorkflowDto>): List<String> {
        return workflows.nodes
            .filter { workflow -> workflow.isEnabled }
            .map { workflow -> workflow.name }
    }

    private fun toOwnerBoard(board: OwnerBoardDto): OwnerBoard {
        return OwnerBoard(
            id = board.id,
            title = board.title,
            url = board.url,
            itemCount = board.items
                .totalCount,
            linkedCount = board.repositories
                .totalCount,
        )
    }

    // Нет шаблона в установке — установка неполная, не читается — сбой с причиной, как readLabelsTemplate() в
    // RepositorySetupFacts: решать по неполным фактам нельзя.
    private fun readBoardTemplate(): String {
        val file = launch.pluginRoot
            .resolve(BOARD_TEMPLATE)
        if (file.notExists()) throw TaskError.Failure(message = "$BOARD_TEMPLATE: $NOT_INSTALLED")
        return try {
            file.readText()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
        }
    }
}
