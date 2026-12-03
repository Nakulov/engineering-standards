package io.github.nakulov.standards.task.github

const val JSON_REPOSITORY_TEXT = "{\"id\":1296269,\"name\":\"repo\",\"default_branch\":\"main\"," +
    "\"permissions\":{\"admin\":true}}"
const val JSON_BROKEN_REPOSITORY_TEXT = "{\"id\":1296269,\"name\":\"repo\"}"

fun makeMainRepositoryResponse(): RepositoryResponse {
    return RepositoryResponse(defaultBranch = "main")
}
