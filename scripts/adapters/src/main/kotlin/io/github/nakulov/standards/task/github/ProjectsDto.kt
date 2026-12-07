package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Поля запроса досок, связанных с репозиторием. */
@Serializable
data class ProjectsDto(
    @SerialName("repository")
    val repository: ProjectsRepositoryDto,
)
