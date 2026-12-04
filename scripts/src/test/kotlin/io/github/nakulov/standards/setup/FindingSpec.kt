package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class FindingSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "строка отчёта: ${case.arg1}" },
        case(arg1 = Finding.Status.OK, arg2 = "[ok] доска: нужна доска"),
        case(arg1 = Finding.Status.FIXED, arg2 = "[исправлено] доска: нужна доска"),
        case(arg1 = Finding.Status.DEVIATION, arg2 = "[отклонение] доска: нужна доска"),
        case(arg1 = Finding.Status.NEEDS_CONFIRM, arg2 = "[нужен --confirm] доска: нужна доска"),
        case(arg1 = Finding.Status.UNAVAILABLE, arg2 = "[недоступно] доска: нужна доска"),
        case(arg1 = Finding.Status.WAITING_CI, arg2 = "[ждёт CI] доска: нужна доска"),
        case(arg1 = Finding.Status.NOTE, arg2 = "[заметка] доска: нужна доска"),
    ) { status, expected ->
        shouldReturnTest(expected) {
            makeFinding(status).line()
        }
    }

    withGivens(
        nameFn = { case -> "роняет проверку: ${case.arg1}" },
        case(arg1 = Finding.Status.OK, arg2 = false),
        case(arg1 = Finding.Status.FIXED, arg2 = false),
        case(arg1 = Finding.Status.DEVIATION, arg2 = true),
        case(arg1 = Finding.Status.NEEDS_CONFIRM, arg2 = true),
        case(arg1 = Finding.Status.UNAVAILABLE, arg2 = false),
        case(arg1 = Finding.Status.WAITING_CI, arg2 = false),
        case(arg1 = Finding.Status.NOTE, arg2 = false),
    ) { status, expected ->
        shouldReturnTest(expected) {
            status.failing
        }
    }
})
