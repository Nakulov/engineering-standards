package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Workflow доски — встроенная автоматизация GitHub Projects. */
@Serializable
data class WorkflowDto(
    @SerialName("name")
    val name: String,
    @SerialName("enabled")
    val isEnabled: Boolean,
)
