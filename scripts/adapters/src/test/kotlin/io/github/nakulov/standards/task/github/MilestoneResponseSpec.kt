package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class MilestoneResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/milestone.json",
            expected = MilestoneResponse(url = "https://github.com/o/r/milestone/1"),
        )
    }
})
