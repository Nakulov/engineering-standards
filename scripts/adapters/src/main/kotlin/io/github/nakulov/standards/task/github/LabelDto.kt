package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Метка в списке меток репозитория; описания нет — GitHub присылает `null`. */
@Serializable
data class LabelDto(
    @SerialName("name")
    val name: String,
    @SerialName("color")
    val color: String,
    @SerialName("description")
    val description: String? = null,
)
