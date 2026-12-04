package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Вариант поля Status доски — в ответе и в теле `updateProjectV2Field`. [id] `null` — новый вариант: в тело ключ не
 * пишется ([GitHubJson] не кодирует значения по умолчанию), GitHub выдаёт id сам.
 */
@Serializable
data class StatusOptionDto(
    @SerialName("name")
    val name: String,
    @SerialName("color")
    val color: String,
    @SerialName("description")
    val description: String,
    @SerialName("id")
    val id: String? = null,
)
