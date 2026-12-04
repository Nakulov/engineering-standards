package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Репозиторий: владелец [owner] и связанные доски [boards] — одна страница. */
@Serializable
data class BoardRepositoryDto(
    @SerialName("id")
    val id: String,
    @SerialName("name")
    val name: String,
    @SerialName("owner")
    val owner: NodeIdDto,
    @SerialName("projectsV2")
    val boards: NodesDto<LinkedBoardDto>,
)
