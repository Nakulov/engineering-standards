package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ на создание вехи: [url] — страница вехи в вебе. */
@Serializable
data class MilestoneResponse(
    @SerialName("html_url")
    val url: String,
)
