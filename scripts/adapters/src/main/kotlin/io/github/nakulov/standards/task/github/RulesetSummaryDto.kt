package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Элемент списка `gh api repos/{owner}/{repo}/rulesets`: подробности ruleset'а — отдельным запросом по [id]. */
@Serializable
data class RulesetSummaryDto(
    @SerialName("id")
    val id: Long,
    @SerialName("name")
    val name: String,
)
