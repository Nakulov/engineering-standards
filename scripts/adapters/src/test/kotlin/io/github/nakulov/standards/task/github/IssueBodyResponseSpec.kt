package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class IssueBodyResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/issue_body.json",
            expected = IssueBodyResponse(body = "## Проблема\nСтрока с табуляцией:\tтут\r\nи перевод строки"),
        )
    }
})
