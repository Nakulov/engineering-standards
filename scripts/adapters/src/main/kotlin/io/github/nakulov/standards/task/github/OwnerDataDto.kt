package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Поля запроса по владельцу; [repositoryOwner] `null` — владельца с таким логином нет. */
@Serializable
data class OwnerDataDto<T>(
    @SerialName("repositoryOwner")
    val repositoryOwner: T? = null,
)
