package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ReleaseActionSpec : BehaviorSpec({
    shouldReturnTest(expected = RELEASE_DESCRIBE, options = TestOptions(name = "строка вместо выполнения")) {
        makeInstallRelease().describe()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "установка не удаляет")) {
        makeInstallRelease().isDestructive
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(
            arg1 = "прежняя версия есть",
            arg2 = makeInstallRelease(),
            arg3 = RELEASE_REPORT_UPDATED,
        ),
        case(
            arg1 = "task не был установлен",
            arg2 = makeFirstInstallRelease(),
            arg3 = RELEASE_REPORT_NEW,
        ),
    ) { name, action, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            action.report()
        }
    }
})
