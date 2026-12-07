package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `gh issue view --json body`: [body] — текст как есть, с табуляциями и переводами строк. */
@Serializable
data class IssueBodyResponse(
    @SerialName("body")
    val body: String,
)
