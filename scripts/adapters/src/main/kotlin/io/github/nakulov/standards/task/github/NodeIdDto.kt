package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Узел GraphQL, от которого нужен только [id]. */
@Serializable
data class NodeIdDto(
    @SerialName("id")
    val id: String,
)
