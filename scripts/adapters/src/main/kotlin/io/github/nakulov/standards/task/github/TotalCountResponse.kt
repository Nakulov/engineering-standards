package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ списка GitHub, где нужно только число элементов: прогоны проверки, workflow. */
@Serializable
data class TotalCountResponse(
    @SerialName("total_count")
    val totalCount: Int,
)
