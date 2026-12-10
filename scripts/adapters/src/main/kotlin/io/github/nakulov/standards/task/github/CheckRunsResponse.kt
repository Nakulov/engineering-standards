package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Ответ `GET repos/{owner}/{repo}/commits/{ref}/check-runs`: последние запуски проверок коммита. */
@Serializable
data class CheckRunsResponse(
    @SerialName("check_runs")
    val checkRuns: List<CheckRunDto>,
)
