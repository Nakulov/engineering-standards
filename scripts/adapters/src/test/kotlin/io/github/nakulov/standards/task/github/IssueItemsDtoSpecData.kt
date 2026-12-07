package io.github.nakulov.standards.task.github

fun makeIssueItemsResponse(): GraphqlResponse<IssueItemsDto> {
    return GraphqlResponse(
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
    )
}
