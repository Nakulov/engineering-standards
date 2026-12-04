package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Узел GraphQL, от которого нужен только [id]. */
@Serializable
data class NodeIdDto(
    val id: String,
)
