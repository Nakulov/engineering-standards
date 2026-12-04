package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Связь GraphQL — только узлы [nodes]: `pageInfo` читает `gh --paginate`, DTO он не нужен. */
@Serializable
data class NodesDto<T>(
    @SerialName("nodes")
    val nodes: List<T>,
)
