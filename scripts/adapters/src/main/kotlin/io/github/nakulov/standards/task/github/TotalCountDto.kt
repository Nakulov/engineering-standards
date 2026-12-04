package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Число узлов связи GraphQL без самих узлов. */
@Serializable
data class TotalCountDto(
    @SerialName("totalCount")
    val totalCount: Int,
)
