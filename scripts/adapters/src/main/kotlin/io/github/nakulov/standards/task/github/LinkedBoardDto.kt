package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Доска, связанная с репозиторием; [field] `null` — поля Status нет. */
@Serializable
data class LinkedBoardDto(
    val id: String,
    val url: String,
    val workflows: NodesDto<WorkflowDto>,
    val field: StatusFieldDto? = null,
)
