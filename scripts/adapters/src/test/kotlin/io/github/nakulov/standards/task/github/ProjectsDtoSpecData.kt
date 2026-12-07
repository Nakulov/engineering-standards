package io.github.nakulov.standards.task.github

fun makeProjectsResponse(): GraphqlResponse<ProjectsDto> {
    return GraphqlResponse(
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
    )
}
