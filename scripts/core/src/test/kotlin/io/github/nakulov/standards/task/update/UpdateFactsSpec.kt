package io.github.nakulov.standards.task.update

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

private const val INSTALLED = "1.0.5"
private const val FIRST = "1.0.9"
private const val SECOND = "1.0.10"

class UpdateFactsSpec : BehaviorSpec({
    shouldReturnTest(expected = INSTALLED, options = TestOptions(name = "установленная версия")) {
        UpdateFacts(installed = INSTALLED, versions = listOf(FIRST)).installed
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "task не установлен")) {
        UpdateFacts(installed = null, versions = listOf(FIRST)).installed
    }

    shouldReturnTest(
        expected = UpdateFacts(installed = INSTALLED, versions = listOf(FIRST, SECOND)),
        options = TestOptions(name = "copy заменяет версии"),
    ) {
        UpdateFacts(installed = INSTALLED, versions = listOf(FIRST)).copy(versions = listOf(FIRST, SECOND))
    }
})
