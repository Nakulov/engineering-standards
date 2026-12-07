package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Доска: [number] и владелец — из них строится REST-путь `<orgs|users>/<логин>/projectsV2/<номер>`. */
@Serializable
data class ProjectRefDto(
    @SerialName("number")
    val number: Int,
    @SerialName("owner")
    val owner: ProjectOwnerDto,
)
