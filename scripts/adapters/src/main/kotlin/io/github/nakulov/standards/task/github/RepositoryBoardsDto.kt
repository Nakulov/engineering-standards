package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Поля запроса досок репозитория. */
@Serializable
data class RepositoryBoardsDto(
    @SerialName("repository")
    val repository: BoardRepositoryDto,
)
