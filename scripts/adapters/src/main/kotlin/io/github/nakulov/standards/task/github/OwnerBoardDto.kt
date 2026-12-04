package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Доска владельца: [items] — карточки, [repositories] — связанные репозитории. */
@Serializable
data class OwnerBoardDto(
    val id: String,
    val title: String,
    val url: String,
    val items: TotalCountDto,
    val repositories: TotalCountDto,
)
