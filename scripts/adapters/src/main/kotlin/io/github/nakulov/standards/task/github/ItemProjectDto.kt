package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Доска элемента и её поле Status; [field] `null` — поля Status нет. */
@Serializable
data class ItemProjectDto(
    @SerialName("id")
    val id: String,
    @SerialName("field")
    val field: StatusFieldDto? = null,
)
