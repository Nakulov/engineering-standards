package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Элемент задачи на доске; [status] `null` — статус не выставлен. */
@Serializable
data class BoardItemDto(
    @SerialName("id")
    val id: String,
    @SerialName("project")
    val project: ItemProjectDto,
    @SerialName("fieldValueByName")
    val status: ItemStatusDto? = null,
)
