package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class StatusOptionsRequestSpec : BehaviorSpec({
    val request = StatusOptionsRequest(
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

    withJson(json = GitHubJson.format) {
        shouldEncodeTest(value = request, resource = "dto/github/status_options_request.json")
        shouldDecodeTest(resource = "dto/github/status_options_request.json", expected = request)
    }
})
