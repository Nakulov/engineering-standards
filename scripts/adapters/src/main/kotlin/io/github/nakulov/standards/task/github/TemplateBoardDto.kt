package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Доска-шаблон: id для копии и её workflow. */
@Serializable
data class TemplateBoardDto(
    @SerialName("id")
    val id: String,
    @SerialName("workflows")
    val workflows: NodesDto<WorkflowDto>,
)
