package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Владелец репозитория: нужен только [login]. */
@Serializable
data class OwnerLoginDto(
    @SerialName("login")
    val login: String,
)
