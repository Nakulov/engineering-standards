package io.github.nakulov.standards.task.setup

import io.github.nakulov.standards.setup.Setup

/**
 * Элемент списка `setup`, пока шаги переводят на схему ядра: [Core] — шаг ядра, [Legacy] — прежний шаг, его вывод
 * не меняется. Перевод шага — замена `Legacy(…)` на `Core(…)` на том же месте списка.
 */
sealed interface SetupEntry {

    data class Core(
        val step: SetupStep,
    ) : SetupEntry

    data class Legacy(
        val step: Setup.Step,
    ) : SetupEntry
}
