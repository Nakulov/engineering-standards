package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class StatusOptionsRequestSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldEncodeTest(value = makeQuotedStatusOptionsRequest(), resource = STATUS_OPTIONS_RESOURCE)
        shouldDecodeTest(resource = STATUS_OPTIONS_RESOURCE, expected = makeQuotedStatusOptionsRequest())
    }
})
