package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RepositoryPermissionsResponseSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/repository_permissions.json",
            expected = RepositoryPermissionsResponse(permissions = PermissionsDto(isAdmin = true)),
        )
    }
})
