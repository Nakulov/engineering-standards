package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Запуск проверки: [status] — `queued`, `in_progress`, `completed`; [conclusion] — итог, до завершения — `null`. */
@Serializable
data class CheckRunDto(
    @SerialName("status")
    val status: String,
    @SerialName("conclusion")
    val conclusion: String? = null,
)
