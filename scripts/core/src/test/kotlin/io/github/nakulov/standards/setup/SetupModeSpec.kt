package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class SetupModeSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "режим: ${case.arg2}, удаляющее: ${case.arg3.isDestructive}" },
        case(arg1 = ActionStatus.DEVIATION, arg2 = SetupMode.CHECK, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.DEVIATION, arg2 = SetupMode.CHECK, arg3 = makeDestructiveAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.APPLY, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.NEEDS_CONFIRM, arg2 = SetupMode.APPLY, arg3 = makeDestructiveAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.CONFIRM, arg3 = makeSafeAction()),
        case(arg1 = ActionStatus.FIXED, arg2 = SetupMode.CONFIRM, arg3 = makeDestructiveAction()),
    ) { expected, mode, action ->
        shouldReturnTest(expected) {
            mode.statusOf(action)
        }
    }
})
