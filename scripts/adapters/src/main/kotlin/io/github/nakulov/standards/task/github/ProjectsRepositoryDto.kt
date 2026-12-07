package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Репозиторий и связанные с ним доски [projects] — одна страница. */
@Serializable
data class ProjectsRepositoryDto(
    @SerialName("projectsV2")
    val projects: NodesDto<ProjectRefDto>,
)
