package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class CheckActionSpec : BehaviorSpec({
    val check = CheckAction.RunCheck(command = "./gradlew build")

    shouldReturnTest(expected = "запустить проверку «./gradlew build»") {
        check.describe()
    }

    shouldReturnTest(expected = "проверка «./gradlew build» — прошла") {
        check.report()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "проверка не удаляет")) {
        check.isDestructive
    }
})
