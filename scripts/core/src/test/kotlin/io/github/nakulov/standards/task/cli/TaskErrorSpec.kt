package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class TaskErrorSpec : BehaviorSpec({
    withGivens(
        nameFn = { given -> "код выхода ${given.arg1}" },
        case(arg1 = 1, arg2 = TaskError.Refusal(message = "задача не Groomed")),
        case(arg1 = 2, arg2 = TaskError.Failure(message = "gh: HTTP 502")),
    ) { expected, error ->
        shouldReturnTest(expected) {
            error.exitCode
        }
    }
})
