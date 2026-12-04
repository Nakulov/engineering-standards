package io.github.nakulov.standards.task.github

const val GRAPHQL_BOARD_ID = "PVT_7"
const val GRAPHQL_REPOSITORY_NAME = "my-service"
const val GRAPHQL_BOARD_URL = "https://github.com/users/owner/projects/7"

fun makeRepositoryBoardsResponse(): GraphqlResponse<RepositoryBoardsDto> {
    return GraphqlResponse(
        data = RepositoryBoardsDto(
            repository = BoardRepositoryDto(
                id = "R_1",
                name = GRAPHQL_REPOSITORY_NAME,
                owner = NodeIdDto(id = "U_1"),
                boards = NodesDto(
                    nodes = listOf(
                        makeStatusFieldBoard(),
                        makeNotSingleSelectBoard(),
                        makeNoStatusFieldBoard(),
                    ),
                ),
            ),
        ),
    )
}

private fun makeStatusFieldBoard(): LinkedBoardDto {
    return LinkedBoardDto(
        id = GRAPHQL_BOARD_ID,
        url = GRAPHQL_BOARD_URL,
        workflows = makeBoardWorkflows(),
        field = StatusFieldDto(
            options = listOf(
                StatusOptionDto(
                    name = "Backlog",
                    color = "BLUE",
                    description = "Ещё не взята",
                    id = "o1",
                ),
            ),
            id = "PVTSSF_1",
        ),
    )
}

// Поле Status не одиночного выбора GitHub отдаёт пустым объектом.
private fun makeNotSingleSelectBoard(): LinkedBoardDto {
    return LinkedBoardDto(
        id = "PVT_8",
        url = "https://github.com/users/owner/projects/8",
        workflows = NodesDto(nodes = emptyList()),
        field = StatusFieldDto(),
    )
}

private fun makeNoStatusFieldBoard(): LinkedBoardDto {
    return LinkedBoardDto(
        id = "PVT_9",
        url = "https://github.com/users/owner/projects/9",
        workflows = NodesDto(nodes = emptyList()),
    )
}

private fun makeBoardWorkflows(): NodesDto<WorkflowDto> {
    return NodesDto(
        nodes = listOf(
            WorkflowDto(name = "Item closed", isEnabled = true),
            WorkflowDto(name = "Auto-archive items", isEnabled = false),
        ),
    )
}

fun makeTemplateBoardResponse(): GraphqlResponse<OwnerDataDto<TemplateOwnerDto>> {
    return GraphqlResponse(
        data = OwnerDataDto(
            repositoryOwner = TemplateOwnerDto(
                board = TemplateBoardDto(
                    id = "PVT_template",
                    workflows = makeBoardWorkflows(),
                ),
            ),
        ),
    )
}

fun makeOwnerBoardsResponse(): GraphqlResponse<OwnerDataDto<BoardOwnerDto>> {
    return GraphqlResponse(
        data = OwnerDataDto(
            repositoryOwner = BoardOwnerDto(
                boards = NodesDto(
                    nodes = listOf(
                        OwnerBoardDto(
                            id = GRAPHQL_BOARD_ID,
                            title = GRAPHQL_REPOSITORY_NAME,
                            url = GRAPHQL_BOARD_URL,
                            items = TotalCountDto(totalCount = 0),
                            repositories = TotalCountDto(totalCount = 1),
                        ),
                    ),
                ),
            ),
        ),
    )
}
