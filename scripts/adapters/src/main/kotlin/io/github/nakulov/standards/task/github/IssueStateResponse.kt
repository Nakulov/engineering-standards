package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh issue view --json state,labels`: [state] — `OPEN` или `CLOSED`. */
@Serializable
data class IssueStateResponse(
    @SerialName("state")
    val state: String,
    @SerialName("labels")
    val labels: List<LabelDto>,
)
