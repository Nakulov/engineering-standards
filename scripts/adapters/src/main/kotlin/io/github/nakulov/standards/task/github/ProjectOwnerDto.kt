package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Владелец доски: [typename] — `Organization` или `User`. */
@Serializable
data class ProjectOwnerDto(
    @SerialName("__typename")
    val typename: String,
    @SerialName("login")
    val login: String,
)
