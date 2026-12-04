package io.github.nakulov.standards.task.github

import kotlinx.serialization.Serializable

/** Тело `gh api graphql --input -` для `updateProjectV2Field`: GitHub заменяет варианты поля целым списком. */
@Serializable
data class StatusOptionsRequest(
    val query: String,
    val variables: StatusOptionsVariablesDto,
)
