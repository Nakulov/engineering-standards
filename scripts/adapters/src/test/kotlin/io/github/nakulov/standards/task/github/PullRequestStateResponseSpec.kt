package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class PullRequestStateResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/pull_request_state.json",
            expected = PullRequestStateResponse(number = 32, state = "MERGED"),
        )
    }
})
