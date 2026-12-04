package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Объект ссылки git: [sha] коммита, на который указывает ветка. */
@Serializable
data class RefObjectDto(
    @SerialName("sha")
    val sha: String,
)
