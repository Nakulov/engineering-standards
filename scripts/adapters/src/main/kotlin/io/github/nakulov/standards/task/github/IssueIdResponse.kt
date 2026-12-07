package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api repos/{owner}/{repo}/issues/N`: [id] — числовой id, не номер задачи; больше `Int`. */
@Serializable
data class IssueIdResponse(
    @SerialName("id")
    val id: Long,
)
