package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Владелец репозитория и его доски [boards] — одна страница. */
@Serializable
data class BoardOwnerDto(
    @SerialName("projectsV2")
    val boards: NodesDto<OwnerBoardDto>,
)
