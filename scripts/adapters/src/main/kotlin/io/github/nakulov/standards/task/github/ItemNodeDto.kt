package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Элемент доски в REST-списке: [id] — глобальный id (`node_id`), не числовой. */
@Serializable
data class ItemNodeDto(
    @SerialName("node_id")
    val id: String,
)
