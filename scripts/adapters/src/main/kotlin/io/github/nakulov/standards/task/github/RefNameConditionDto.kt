package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Шаблоны ссылок ruleset'а: [include] — к каким применяется, [exclude] — какие исключены. */
@Serializable
data class RefNameConditionDto(
    @SerialName("include")
    val include: List<String>,
    @SerialName("exclude")
    val exclude: List<String>,
)
