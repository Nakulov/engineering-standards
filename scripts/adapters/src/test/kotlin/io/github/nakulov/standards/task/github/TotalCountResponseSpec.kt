package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class TotalCountResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/check_runs.json", expected = TotalCountResponse(totalCount = 1))
    }
})
