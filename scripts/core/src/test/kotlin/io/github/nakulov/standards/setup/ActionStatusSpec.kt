package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class ActionStatusSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "статус действия: ${case.arg2}" },
        case(arg1 = false, arg2 = ActionStatus.FIXED),
        case(arg1 = true, arg2 = ActionStatus.DEVIATION),
        case(arg1 = true, arg2 = ActionStatus.NEEDS_CONFIRM),
    ) { expected, status ->
        shouldReturnTest(expected) {
            status.isFailing
        }
    }
})
