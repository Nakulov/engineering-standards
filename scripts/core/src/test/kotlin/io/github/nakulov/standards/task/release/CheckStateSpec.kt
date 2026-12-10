package io.github.nakulov.standards.task.release

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.kotest.core.spec.style.BehaviorSpec

class CheckStateSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "проверка check: ${case.arg1}" },
        case(arg1 = CheckState.SUCCESS, arg2 = null),
        case(
            arg1 = CheckState.PENDING,
            arg2 = Decision.Refused(
                text = "проверка check на последнем коммите origin/dev ещё идёт — дождитесь и повторите",
            ),
        ),
        case(
            arg1 = CheckState.FAILED,
            arg2 = Decision.Refused(text = "проверка check на последнем коммите origin/dev не прошла — почините dev"),
        ),
        case(
            arg1 = CheckState.MISSING,
            arg2 = Decision.Refused(
                text = "проверка check на последнем коммите origin/dev не запускалась — запустите workflow " +
                    "«Проверка» на dev",
            ),
        ),
    ) { state, expected ->
        shouldReturnTest(expected) {
            state.findRefusal()
        }
    }
})
