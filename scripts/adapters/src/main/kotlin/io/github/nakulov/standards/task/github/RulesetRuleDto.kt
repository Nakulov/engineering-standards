package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Правило ruleset'а: [type] — тип в API, [parameters] — только у правил с параметрами. */
@Serializable
data class RulesetRuleDto(
    val type: String,
    val parameters: RulesetParametersDto? = null,
)
