package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class LabelDtoSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/label.json", expected = LabelDto(name = "bug", color = "f29513"))
    }
})
