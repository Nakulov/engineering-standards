package io.github.nakulov.standards.setup

/**
 * Доска-шаблон на GitHub: [id] — источник копии, [enabledWorkflows] — workflow, которые должны быть включены на доске
 * репозитория: API их не включает, переносит только копия.
 */
data class BoardTemplate(
    val id: String,
    val enabledWorkflows: List<String>,
)
