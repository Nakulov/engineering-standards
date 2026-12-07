package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh pr view --json body`. */
@Serializable
data class PullRequestBodyResponse(
    @SerialName("body")
    val body: String,
)
