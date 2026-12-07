package io.github.nakulov.standards.task.github

fun makeIssueItemsResponse(): GraphqlResponse<IssueItemsDto> {
    return GraphqlResponse(
        data = IssueItemsDto(
            node = IssueProjectItemsDto(
                projectItems = NodesDto(
                    nodes = listOf(
                        BoardItemDto(
                            id = "PVTI_13",
                            project = ItemProjectDto(id = "PVT_10", field = makeStatusField()),
                            status = ItemStatusDto(name = "Groomed"),
                        ),
                    ),
                ),
            ),
        ),
    )
}

private fun makeStatusField(): StatusFieldDto {
    return StatusFieldDto(
        options = listOf(
            makeStatusOption(name = "Backlog", color = "GRAY", id = "b1"),
            makeStatusOption(name = "Groomed", color = "BLUE", id = "g1"),
            makeStatusOption(name = "A=b;c", color = "RED", id = "s1"),
        ),
        id = "PVTSSF_status",
    )
}

private fun makeStatusOption(
    name: String,
    color: String,
    id: String,
): StatusOptionDto {
    return StatusOptionDto(name = name, color = color, description = "", id = id)
}
