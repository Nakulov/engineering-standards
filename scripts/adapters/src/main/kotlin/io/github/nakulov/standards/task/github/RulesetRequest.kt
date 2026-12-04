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
    val name: String,
    val target: String,
    val enforcement: String,
    @SerialName("bypass_actors")
    val bypassActors: List<JsonObject>,
    val conditions: RulesetConditionsDto,
    val rules: List<RulesetRuleDto>,
)
