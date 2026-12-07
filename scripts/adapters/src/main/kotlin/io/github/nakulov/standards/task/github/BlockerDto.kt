package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Блокирующая задача в списке `blocked_by`: [state] — `open` или `closed` (REST пишет строчными). */
@Serializable
data class BlockerDto(
    @SerialName("number")
    val number: Int,
    @SerialName("state")
    val state: String,
)
