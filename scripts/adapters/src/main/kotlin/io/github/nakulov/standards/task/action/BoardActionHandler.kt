package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.BoardAction
import io.github.nakulov.standards.action.StatusOption
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.StatusOptionDto
import io.github.nakulov.standards.task.github.StatusOptionsRequest
import io.github.nakulov.standards.task.github.StatusOptionsVariablesDto
import jakarta.inject.Inject
import kotlinx.serialization.serializer

private const val GRAPHQL = "graphql"
private const val FIELD = "-f"
private const val COPY_MUTATION = "mutation(\$template:ID!,\$owner:ID!,\$title:String!){copyProjectV2(input:{" +
    "projectId:\$template,ownerId:\$owner,title:\$title,includeDraftIssues:false}){projectV2{id}}}"
private const val LINK_MUTATION = "mutation(\$project:ID!,\$repository:ID!){linkProjectV2ToRepository(input:{" +
    "projectId:\$project,repositoryId:\$repository}){repository{id}}}"
private const val STATUSES_MUTATION = "mutation(\$field:ID!,\$options:[ProjectV2SingleSelectFieldOptionInput!]){" +
    "updateProjectV2Field(input:{fieldId:\$field,singleSelectOptions:\$options}){projectV2Field{" +
    "... on ProjectV2SingleSelectField{id}}}}"

/**
 * Выполнение действий шага `setup` «доска». Новый тип [BoardAction] — ветка здесь. Ответы мутаций не читаются:
 * следующий проход видит результат как факт.
 */
class BoardActionHandler
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun perform(action: BoardAction) {
        when (action) {
            is BoardAction.CopyBoard -> copyBoard(action)
            is BoardAction.LinkBoard -> linkBoard(action)
            is BoardAction.UpdateStatusOptions -> updateStatusOptions(action)
        }
    }

    // Черновики шаблона не копируются: они стали бы карточками новой доски.
    private fun copyBoard(action: BoardAction.CopyBoard) {
        gitHub.write(
            listOf(
                API,
                GRAPHQL,
                FIELD,
                "query=$COPY_MUTATION",
                FIELD,
                "template=${action.templateId}",
                FIELD,
                "owner=${action.ownerId}",
                FIELD,
                "title=${action.title}",
            ),
        )
    }

    private fun linkBoard(action: BoardAction.LinkBoard) {
        gitHub.write(
            listOf(
                API,
                GRAPHQL,
                FIELD,
                "query=$LINK_MUTATION",
                FIELD,
                "project=${action.boardId}",
                FIELD,
                "repository=${action.repositoryId}",
            ),
        )
    }

    // Тело — в stdin `gh` (`--input -`): список вариантов полями `-f` не передать, а временный файл остался бы на диске
    // после `kill -9`.
    private fun updateStatusOptions(action: BoardAction.UpdateStatusOptions) {
        val request = StatusOptionsRequest(
            query = STATUSES_MUTATION,
            variables = StatusOptionsVariablesDto(
                field = action.fieldId,
                options = action.options
                    .map { option -> toDto(option) },
            ),
        )
        val body = GitHubJson.format
            .encodeToString(serializer<StatusOptionsRequest>(), request)
        val args = listOf(
            API,
            GRAPHQL,
            "--input",
            "-",
        )
        gitHub.write(args, input = body)
    }

    private fun toDto(option: StatusOption): StatusOptionDto {
        return StatusOptionDto(
            name = option.name,
            color = option.color,
            description = option.description,
            id = option.id,
        )
    }
}
