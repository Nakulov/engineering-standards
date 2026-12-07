package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class PullRequestBodyResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/pull_request_body.json",
            expected = PullRequestBodyResponse(body = "Closes #13\n\nОписание\r\nс табуляцией:\tтут"),
        )
    }
})
