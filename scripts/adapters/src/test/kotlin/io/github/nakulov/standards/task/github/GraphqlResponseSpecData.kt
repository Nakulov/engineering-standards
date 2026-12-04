package io.github.nakulov.standards.task.github

fun makeRepositoryBoardsResponse(): GraphqlResponse<RepositoryBoardsDto> {
    return GraphqlResponse(
        data = RepositoryBoardsDto(
            repository = BoardRepositoryDto(
                id = "R_1",
                name = "my-service",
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
        id = "PVT_7",
        url = "https://github.com/users/owner/projects/7",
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
