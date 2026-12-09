package io.github.nakulov.standards.task.update

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class UpdateFactsSpec : BehaviorSpec({
    shouldReturnTest(expected = "1.0.5", options = TestOptions(name = "установленная версия")) {
        makeInstalledFacts().installed
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "task не установлен")) {
        makeNotInstalledFacts().installed
    }

    shouldReturnTest(expected = makeCopiedFacts(), options = TestOptions(name = "copy заменяет версии")) {
        makeInstalledFacts().copy(versions = listOf("1.0.9", "1.0.10"))
    }

    withGivens(
        nameFn = { case -> "решение: ${case.arg1}" },
        case(
            arg1 = "установлена старше — 1.0.10 новее 1.0.9",
            arg2 = makeOlderInstalledFacts(),
            arg3 = makeUpdateFromNineProceed(),
        ),
        case(
            arg1 = "task не установлен",
            arg2 = makeNotInstalledFacts(),
            arg3 = makeFirstInstallProceed(),
        ),
        case(
            arg1 = "локальная сборка 0.0.0-SNAPSHOT",
            arg2 = makeLocalBuildFacts(),
            arg3 = makeLocalBuildProceed(),
        ),
        case(
            arg1 = "сборка dev младше выпуска — 1.1.0 новее 1.1.0-dev.5",
            arg2 = makeDevBeforeReleaseFacts(),
            arg3 = makeDevBeforeReleaseProceed(),
        ),
        case(
            arg1 = "старая 1.0.36 младше сборки 1.1.0-dev.3",
            arg2 = makeLegacyInstalledFacts(),
            arg3 = makeLegacyInstalledProceed(),
        ),
        case(
            arg1 = "сборки dev по номеру — 1.1.1-dev.10 новее 1.1.1-dev.9",
            arg2 = makeDevNumberFacts(),
            arg3 = makeDevNumberProceed(),
        ),
        case(
            arg1 = "установлена версия не по формату",
            arg2 = makeUnknownInstalledFacts(),
            arg3 = makeUnknownInstalledProceed(),
        ),
        case(
            arg1 = "установлена последняя",
            arg2 = makeCurrentFacts(),
            arg3 = makeCurrentNote(),
        ),
        case(
            arg1 = "установлена новее опубликованной",
            arg2 = makeAheadFacts(),
            arg3 = makeAheadNote(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideUpdate()
        }
    }
})
