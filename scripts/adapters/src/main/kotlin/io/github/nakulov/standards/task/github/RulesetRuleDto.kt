package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Правило ruleset'а: [type] — тип в API, [parameters] — только у правил с параметрами. */
@Serializable
data class RulesetRuleDto(
    @SerialName("type")
    val type: String,
    @SerialName("parameters")
    val parameters: RulesetParametersDto? = null,
)
