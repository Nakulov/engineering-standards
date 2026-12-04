package io.github.nakulov.standards.task.github

const val STATUS_OPTIONS_RESOURCE = "dto/github/status_options_request.json"

fun makeQuotedStatusOptionsRequest(): StatusOptionsRequest {
    return StatusOptionsRequest(
        query = "mutation { updateProjectV2Field }",
        variables = StatusOptionsVariablesDto(
            field = "PVTSSF_1",
            options = listOf(
                StatusOptionDto(
                    name = "Backlog",
                    color = "BLUE",
                    description = "Задача \"на потом\"\nвторая строка",
                    id = "o1",
                ),
                StatusOptionDto(
                    name = "Groomed",
                    color = "GRAY",
                    description = "",
                ),
            ),
        ),
    )
}
