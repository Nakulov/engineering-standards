package io.github.nakulov.standards.task.groomed

import io.github.nakulov.standards.fact.FactSource

/** Аргументы `task groomed <N>`: задача [issue]. */
data class GroomedRequest(
    val issue: Int,
)

/** Факты решения [decideGroomed]: задача со статусом на доске. */
fun GroomedRequest.collectGroomedFacts(source: FactSource): GroomedFacts {
    return GroomedFacts(task = source.getTask(issue))
}
