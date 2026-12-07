package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class IssueStateResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/issue_state.json",
            expected = IssueStateResponse(
                state = "OPEN",
                labels = listOf(
                    LabelDto(name = "area: a,b", color = "FBCA04"),
                    LabelDto(
                        name = "type:task",
                        color = "0E8A16",
                        description = "Тип: задача",
                    ),
                ),
            ),
        )
    }
})
