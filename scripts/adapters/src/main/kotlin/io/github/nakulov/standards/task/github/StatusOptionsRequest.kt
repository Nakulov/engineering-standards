package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Тело `gh api graphql --input -` для `updateProjectV2Field`: GitHub заменяет варианты поля целым списком. */
@Serializable
data class StatusOptionsRequest(
    @SerialName("query")
    val query: String,
    @SerialName("variables")
    val variables: StatusOptionsVariablesDto,
)
