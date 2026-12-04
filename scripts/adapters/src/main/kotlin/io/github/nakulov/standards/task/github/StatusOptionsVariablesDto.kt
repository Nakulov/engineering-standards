package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Переменные мутации `updateProjectV2Field`: поле Status [field] и все его варианты [options] по порядку колонок. */
@Serializable
data class StatusOptionsVariablesDto(
    @SerialName("field")
    val field: String,
    @SerialName("options")
    val options: List<StatusOptionDto>,
)
