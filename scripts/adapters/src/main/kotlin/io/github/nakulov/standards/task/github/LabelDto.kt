package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Метка в списке меток репозитория; описания нет — GitHub присылает `null`. */
@Serializable
data class LabelDto(
    val name: String,
    val color: String,
    val description: String? = null,
)
