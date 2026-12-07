package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Задача и её элементы на досках: по одному на доску. */
@Serializable
data class IssueProjectItemsDto(
    @SerialName("projectItems")
    val projectItems: NodesDto<BoardItemDto>,
)
