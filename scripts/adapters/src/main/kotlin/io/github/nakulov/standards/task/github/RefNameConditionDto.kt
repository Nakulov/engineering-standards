package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Шаблоны ссылок ruleset'а: [include] — к каким применяется, [exclude] — какие исключены. */
@Serializable
data class RefNameConditionDto(
    val include: List<String>,
    val exclude: List<String>,
)
