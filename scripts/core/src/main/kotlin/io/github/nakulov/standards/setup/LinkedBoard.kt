package io.github.nakulov.standards.setup

/** Доска, связанная с репозиторием; [statusField] `null` — на доске нет поля Status одиночного выбора. */
data class LinkedBoard(
    val id: String,
    val url: String,
    val enabledWorkflows: List<String>,
    val statusField: StatusField? = null,
)
