package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.StepResult

/** Шаг `setup` по схеме ядра: свой кусок фактов → решение ядра шага. Список и порядок шагов — `SetupModule`. */
fun interface SetupStep {

    fun decide(facts: FactSource): StepResult
}
