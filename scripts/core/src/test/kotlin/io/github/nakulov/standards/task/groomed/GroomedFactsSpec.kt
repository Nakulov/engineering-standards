package io.github.nakulov.standards.task.groomed

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class GroomedFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "задача: ${case.arg1}" },
        case(
            arg1 = "закрыта",
            arg2 = makeClosedGroomedFacts(),
            arg3 = makeGroomedRefusal(GROOMED_CLOSED_TEXT),
        ),
        case(
            arg1 = "эпик",
            arg2 = makeEpicGroomedFacts(),
            arg3 = makeGroomedRefusal(GROOMED_EPIC_TEXT),
        ),
        case(
            arg1 = "в Backlog",
            arg2 = makeBacklogGroomedFacts(),
            arg3 = makeGroomedMove(),
        ),
        case(
            arg1 = "уже в Groomed",
            arg2 = makeAlreadyGroomedFacts(),
            arg3 = makeAlreadyGroomedNote(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideGroomed()
        }
    }
})
