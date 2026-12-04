package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Владелец доски-шаблона; [board] `null` — доски с таким номером нет или к ней нет доступа. */
@Serializable
data class TemplateOwnerDto(
    @SerialName("projectV2")
    val board: TemplateBoardDto? = null,
)
