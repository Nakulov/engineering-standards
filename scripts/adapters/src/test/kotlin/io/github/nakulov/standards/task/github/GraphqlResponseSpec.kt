package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class GraphqlResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/repository_boards.json", expected = makeRepositoryBoardsResponse())
        shouldDecodeTest(resource = "dto/github/template_board.json", expected = makeTemplateBoardResponse())
        shouldDecodeTest(resource = "dto/github/owner_boards.json", expected = makeOwnerBoardsResponse())
    }
})
