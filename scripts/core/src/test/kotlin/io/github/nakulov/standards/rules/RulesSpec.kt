package io.github.nakulov.standards.rules

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.Decision
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.confirmVerified
import io.mockk.mockk

class RulesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    shouldReturnTest(expected = Decision.Refused(text = FIRST_REFUSAL)) {
        Rules.findFirstRefusal(
            { null },
            { Decision.Refused(text = FIRST_REFUSAL) },
            { Decision.Refused(text = "второй") },
        )
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "все правила пройдены — null")) {
        Rules.findFirstRefusal({ null }, { null })
    }

    given(name = "первое правило отказало") {
        val later = mockk<RefusalSupplier>()
        `when` {
            Rules.findFirstRefusal({ Decision.Refused(text = FIRST_REFUSAL) }, later)
            then {
                confirmVerified(later)
            }
        }
    }

    withGivens(
        nameFn = { case -> "изменения: ${case.arg2.changes}" },
        case(
            arg1 = Decision.Refused(text = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"),
            arg2 = makeDirtyWorkspace(),
        ),
        case(arg1 = null, arg2 = makeCleanWorkspace()),
    ) { expected, workspace ->
        shouldReturnTest(expected) {
            Rules.findUncommittedRefusal(workspace)
        }
    }

    withGivens(
        nameFn = { case -> "задача открыта: ${case.arg2.isOpen}" },
        case(arg1 = Decision.Refused(text = "#163 закрыта"), arg2 = makeClosedTask()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findClosedRefusal(task)
        }
    }

    withGivens(
        nameFn = { case -> "эпик: ${case.arg2.isEpic}" },
        case(arg1 = Decision.Refused(text = "#163 — эпик: план — на подзадачу"), arg2 = makeEpic()),
        case(arg1 = null, arg2 = makeOpenTask()),
    ) { expected, task ->
        shouldReturnTest(expected) {
            Rules.findEpicRefusal(task, hint = "план — на подзадачу")
        }
    }
})
