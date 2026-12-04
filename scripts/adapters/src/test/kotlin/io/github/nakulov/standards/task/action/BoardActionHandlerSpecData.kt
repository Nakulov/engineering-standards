package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.BoardAction
import io.github.nakulov.standards.action.StatusOption

const val BOARD_WRITE_RESPONSE = "{\"data\":{}}"
const val BOARD_COPY_MUTATION = "mutation(\$template:ID!,\$owner:ID!,\$title:String!){copyProjectV2(input:{" +
    "projectId:\$template,ownerId:\$owner,title:\$title,includeDraftIssues:false}){projectV2{id}}}"
const val BOARD_LINK_MUTATION = "mutation(\$project:ID!,\$repository:ID!){linkProjectV2ToRepository(input:{" +
    "projectId:\$project,repositoryId:\$repository}){repository{id}}}"
const val BOARD_STATUSES_MUTATION = "mutation(\$field:ID!,\$options:[ProjectV2SingleSelectFieldOptionInput!]){" +
    "updateProjectV2Field(input:{fieldId:\$field,singleSelectOptions:\$options}){projectV2Field{" +
    "... on ProjectV2SingleSelectField{id}}}}"

/** Тело одной строкой: у нового варианта ключа id нет, кавычка и перевод строки в описании экранированы. */
const val BOARD_STATUSES_BODY = "{\"query\":\"$BOARD_STATUSES_MUTATION\",\"variables\":{\"field\":\"PVTSSF_1\"," +
    "\"options\":[{\"name\":\"Backlog\",\"color\":\"BLUE\",\"description\":\"Задача \\\"на потом\\\"\\nвторая " +
    "строка\",\"id\":\"o1\"},{\"name\":\"Groomed\",\"color\":\"GRAY\",\"description\":\"\"}]}}"

fun makeMyServiceBoardCopy(): BoardAction.CopyBoard {
    return BoardAction.CopyBoard(
        templateId = "PVT_template",
        ownerId = "U_1",
        title = "my-service",
    )
}

fun makeBoardCopyArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "-f",
        "query=$BOARD_COPY_MUTATION",
        "-f",
        "template=PVT_template",
        "-f",
        "owner=U_1",
        "-f",
        "title=my-service",
    )
}

fun makeFreshBoardLink(): BoardAction.LinkBoard {
    return BoardAction.LinkBoard(
        boardId = "PVT_7",
        url = "https://github.com/users/owner/projects/7",
        repositoryId = "R_1",
    )
}

fun makeBoardLinkArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "-f",
        "query=$BOARD_LINK_MUTATION",
        "-f",
        "project=PVT_7",
        "-f",
        "repository=R_1",
    )
}

fun makeQuotedStatusesUpdate(): BoardAction.UpdateStatusOptions {
    return BoardAction.UpdateStatusOptions(
        fieldId = "PVTSSF_1",
        options = listOf(
            StatusOption(
                name = "Backlog",
                color = "BLUE",
                description = "Задача \"на потом\"\nвторая строка",
                id = "o1",
            ),
            StatusOption(
                name = "Groomed",
                color = "GRAY",
                description = "",
            ),
        ),
    )
}

fun makeStatusOptionsArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--input",
        "-",
    )
}
