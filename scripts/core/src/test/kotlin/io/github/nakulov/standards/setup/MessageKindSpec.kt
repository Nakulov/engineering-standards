package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class MessageKindSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "вид сообщения: ${case.arg2}" },
        case(arg1 = false, arg2 = MessageKind.UNAVAILABLE),
        case(arg1 = false, arg2 = MessageKind.WAITING_CI),
        case(arg1 = false, arg2 = MessageKind.NOTE),
        case(arg1 = true, arg2 = MessageKind.DEVIATION),
    ) { expected, kind ->
        shouldReturnTest(expected) {
            kind.isFailing
        }
    }
})
