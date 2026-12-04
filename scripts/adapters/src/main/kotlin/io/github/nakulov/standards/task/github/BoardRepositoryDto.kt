package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Репозиторий: владелец [owner] и связанные доски [boards] — одна страница. */
@Serializable
data class BoardRepositoryDto(
    val id: String,
    val name: String,
    val owner: NodeIdDto,
    @SerialName("projectsV2")
    val boards: NodesDto<LinkedBoardDto>,
)
