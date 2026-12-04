package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Условия ruleset'а: к каким ссылкам он применяется. */
@Serializable
data class RulesetConditionsDto(
    @SerialName("ref_name")
    val refName: RefNameConditionDto,
)
