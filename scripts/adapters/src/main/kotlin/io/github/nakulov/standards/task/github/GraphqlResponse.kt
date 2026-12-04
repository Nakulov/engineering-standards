package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh api graphql`: [data] — поля запроса; страница списка с `--slurp` — тоже такой ответ. */
@Serializable
data class GraphqlResponse<T>(
    @SerialName("data")
    val data: T,
)
