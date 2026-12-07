package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class IssueItemsDtoSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/issue_board_items.json",
            expected = makeIssueItemsResponse(),
        )
    }
})
