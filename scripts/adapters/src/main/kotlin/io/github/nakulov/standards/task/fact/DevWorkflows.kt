package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.PullRequestTrigger

/** Триггеры `check` и нечитаемые файлы по workflow на `dev`. */
data class DevWorkflows(
    val unparsed: List<String>,
    val checkTriggers: List<PullRequestTrigger>?,
) {
    companion object {
        /** Workflow не читались: прогона `check` на `dev` нет. */
        val NONE = DevWorkflows(unparsed = emptyList(), checkTriggers = null)
    }
}
