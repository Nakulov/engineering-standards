package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Доска владельца: [items] — карточки, [repositories] — связанные репозитории. */
@Serializable
data class OwnerBoardDto(
    @SerialName("id")
    val id: String,
    @SerialName("title")
    val title: String,
    @SerialName("url")
    val url: String,
    @SerialName("items")
    val items: TotalCountDto,
    @SerialName("repositories")
    val repositories: TotalCountDto,
)
