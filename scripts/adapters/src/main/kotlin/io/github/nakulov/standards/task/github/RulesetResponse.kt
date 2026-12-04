package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Ответ `gh api repos/{owner}/{repo}/rulesets/{id}`: ruleset целиком. Нет `bypass_actors` в ответе — обходов не видно,
 * как `length` пустого значения у старого шага.
 */
@Serializable
data class RulesetResponse(
    val id: Long,
    val name: String,
    val target: String,
    val enforcement: String,
    val conditions: RulesetConditionsDto,
    val rules: List<RulesetRuleDto>,
    @SerialName("bypass_actors")
    val bypassActors: List<JsonObject> = emptyList(),
)
