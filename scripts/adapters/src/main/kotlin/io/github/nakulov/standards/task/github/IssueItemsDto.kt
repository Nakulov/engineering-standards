package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Поля запроса элементов доски задачи. */
@Serializable
data class IssueItemsDto(
    @SerialName("node")
    val node: IssueProjectItemsDto,
)
