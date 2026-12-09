package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class CheckRunsResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/check_runs.json",
            expected = CheckRunsResponse(
                checkRuns = listOf(element = CheckRunDto(status = "completed", conclusion = "success")),
            ),
        )
    }
})
