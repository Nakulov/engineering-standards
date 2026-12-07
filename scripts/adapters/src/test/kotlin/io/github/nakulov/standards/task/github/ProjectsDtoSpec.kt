package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class ProjectsDtoSpec : BehaviorSpec({
    withJson(json = GitHubJson.format) {
        shouldDecodeTest(
            resource = "dto/github/repository_projects.json",
            expected = GraphqlResponse(
                data = ProjectsDto(
                    repository = ProjectsRepositoryDto(
                        projects = NodesDto(
                            nodes = listOf(
                                ProjectRefDto(
                                    number = 10,
                                    owner = ProjectOwnerDto(typename = "User", login = "owner"),
                                ),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
})
