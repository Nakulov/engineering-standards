package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}`: только ветка по умолчанию. */
@Serializable
data class RepositoryResponse(
    @SerialName("default_branch")
    val defaultBranch: String,
)
