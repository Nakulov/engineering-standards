package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}`: права. Без токена GitHub их не присылает — [permissions] `null`. */
@Serializable
data class RepositoryPermissionsResponse(
    @SerialName("permissions")
    val permissions: PermissionsDto? = null,
)
