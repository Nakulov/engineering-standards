package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Тело `gh api --method POST|PUT …/rulesets`: ruleset стандарта. [bypassActors] стандарт не допускает — пустой список
 * снимает чужие обходы.
 */
@Serializable
data class RulesetRequest(
    @SerialName("name")
    val name: String,
    @SerialName("target")
    val target: String,
    @SerialName("enforcement")
    val enforcement: String,
    @SerialName("bypass_actors")
    val bypassActors: List<JsonObject>,
    @SerialName("conditions")
    val conditions: RulesetConditionsDto,
    @SerialName("rules")
    val rules: List<RulesetRuleDto>,
)
