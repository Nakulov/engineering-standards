package io.github.nakulov.standards.setup

/** Доска-шаблон из `board.yml`: владелец [owner] и номер доски [number]. */
data class BoardTemplateAddress(
    val owner: String,
    val number: Int,
)
