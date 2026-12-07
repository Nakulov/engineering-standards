package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class IssueItemsDtoSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/issue_board_items.json",
            expected = GraphqlResponse(
                data = IssueItemsDto(
                    node = IssueProjectItemsDto(
                        projectItems = NodesDto(
                            nodes = listOf(
                                BoardItemDto(
                                    id = "PVTI_13",
                                    project = ItemProjectDto(
                                        id = "PVT_10",
                                        field = StatusFieldDto(
                                            options = listOf(
                                                StatusOptionDto(
                                                    name = "Backlog",
                                                    color = "GRAY",
                                                    description = "",
                                                    id = "b1",
                                                ),
                                                StatusOptionDto(
                                                    name = "Groomed",
                                                    color = "BLUE",
                                                    description = "",
                                                    id = "g1",
                                                ),
                                            ),
                                            id = "PVTSSF_status",
                                        ),
                                    ),
                                    status = ItemStatusDto(name = "Groomed"),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
})
