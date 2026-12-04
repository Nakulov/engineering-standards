package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Поле Status доски. Поле с этим именем не одиночного выбора GitHub отдаёт пустым объектом — фрагмент
 * `... on ProjectV2SingleSelectField` не совпал: [id] тогда `null`.
 */
@Serializable
data class StatusFieldDto(
    @SerialName("options")
    val options: List<StatusOptionDto> = emptyList(),
    @SerialName("id")
    val id: String? = null,
)
