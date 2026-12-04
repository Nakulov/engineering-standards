package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Обязательная проверка правила `required_status_checks`: [context] — имя проверки. */
@Serializable
data class StatusCheckDto(
    @SerialName("context")
    val context: String,
)
