package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RepositoryResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/repository.json",
            expected = RepositoryResponse(defaultBranch = "main"),
        )
        shouldEncodeTest(
            value = RepositoryResponse(defaultBranch = "main"),
            resource = "dto/github/repository.json",
        )
    }
})
