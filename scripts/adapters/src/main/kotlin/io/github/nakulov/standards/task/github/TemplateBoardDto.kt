package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Доска-шаблон: id для копии и её workflow. */
@Serializable
data class TemplateBoardDto(
    val id: String,
    val workflows: NodesDto<WorkflowDto>,
)
