package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh pr view --json number,state`: [state] — `OPEN`, `CLOSED` или `MERGED`. */
@Serializable
data class PullRequestStateResponse(
    @SerialName("number")
    val number: Int,
    @SerialName("state")
    val state: String,
)
