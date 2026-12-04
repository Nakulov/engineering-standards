package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Доска, связанная с репозиторием; [field] `null` — поля Status нет. */
@Serializable
data class LinkedBoardDto(
    @SerialName("id")
    val id: String,
    @SerialName("url")
    val url: String,
    @SerialName("workflows")
    val workflows: NodesDto<WorkflowDto>,
    @SerialName("field")
    val field: StatusFieldDto? = null,
)
