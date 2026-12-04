package io.github.nakulov.standards.setup

/**
 * Доска владельца репозитория — кандидат на связь: [itemCount] — карточек на доске, [linkedCount] — связанных
 * репозиториев.
 */
data class OwnerBoard(
    val id: String,
    val title: String,
    val url: String,
    val itemCount: Int,
    val linkedCount: Int,
)
