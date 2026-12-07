package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Значение статуса элемента: поле не одиночного выбора GitHub отдаёт пустым объектом — [name] `null`. */
@Serializable
data class ItemStatusDto(
    @SerialName("name")
    val name: String? = null,
)
