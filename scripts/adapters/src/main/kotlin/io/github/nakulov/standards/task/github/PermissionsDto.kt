package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Права пользователя на репозиторий; из них нужен только [isAdmin]. */
@Serializable
data class PermissionsDto(
    @SerialName("admin")
    val isAdmin: Boolean,
)
