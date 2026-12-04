package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.StatusOption

/** Поле Status доски [id] и его варианты [options] — по порядку колонок. */
data class StatusField(
    val id: String,
    val options: List<StatusOption>,
)
