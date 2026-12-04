package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class GraphqlResponseSpec : BehaviorSpec({
    val repositoryBoards = GraphqlResponse(
        data = RepositoryBoardsDto(
            repository = BoardRepositoryDto(
                id = "R_1",
                name = "my-service",
                owner = NodeIdDto(id = "U_1"),
                boards = NodesDto(
                    nodes = listOf(
                        LinkedBoardDto(
                            id = "PVT_7",
                            url = "https://github.com/users/owner/projects/7",
                            workflows = NodesDto(
                                nodes = listOf(
                                    WorkflowDto(name = "Item closed", isEnabled = true),
                                    WorkflowDto(name = "Auto-archive items", isEnabled = false),
                                ),
                            ),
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
                        ),
                        LinkedBoardDto(
                            id = "PVT_8",
                            url = "https://github.com/users/owner/projects/8",
                            workflows = NodesDto(nodes = emptyList()),
                            field = StatusFieldDto(),
                        ),
                        LinkedBoardDto(
                            id = "PVT_9",
                            url = "https://github.com/users/owner/projects/9",
                            workflows = NodesDto(nodes = emptyList()),
                        ),
                    ),
                ),
            ),
        ),
    )

    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/repository_boards.json", expected = repositoryBoards)
    }
})
