package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Число узлов связи GraphQL без самих узлов. */
@Serializable
data class TotalCountDto(
    val totalCount: Int,
)
