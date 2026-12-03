package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RefResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/ref.json",
            expected = RefResponse(target = RefObjectDto(sha = "aa218f56b14c9653891f9e74264a383fa43fefbd")),
        )
        shouldEncodeTest(
            value = RefResponse(target = RefObjectDto(sha = "aa218f56b14c9653891f9e74264a383fa43fefbd")),
            resource = "dto/github/ref.json",
        )
    }
})
