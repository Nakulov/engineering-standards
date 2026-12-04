package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Поля запроса досок репозитория. */
@Serializable
data class RepositoryBoardsDto(
    val repository: BoardRepositoryDto,
)
