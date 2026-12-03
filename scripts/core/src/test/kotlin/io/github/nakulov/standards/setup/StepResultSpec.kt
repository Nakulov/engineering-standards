package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class StepResultSpec : BehaviorSpec({
    val result = makeAreaResult()

    withGivens(
        nameFn = { case -> "строка действия: ${case.arg2}" },
        case(arg1 = "[исправлено] настройки: has_wiki: true → false", arg2 = ActionStatus.FIXED),
        case(arg1 = "[отклонение] настройки: has_wiki: true → false", arg2 = ActionStatus.DEVIATION),
        case(arg1 = "[нужен --confirm] настройки: has_wiki: true → false", arg2 = ActionStatus.NEEDS_CONFIRM),
    ) { expected, status ->
        shouldReturnTest(expected) {
            result.toActionLine(status, text = RESULT_TEXT)
        }
    }

    withGivens(
        nameFn = { case -> "строка сообщения: ${case.arg2}" },
        case(arg1 = "[недоступно] настройки: has_wiki: true → false", arg2 = MessageKind.UNAVAILABLE),
        case(arg1 = "[ждёт CI] настройки: has_wiki: true → false", arg2 = MessageKind.WAITING_CI),
        case(arg1 = "[заметка] настройки: has_wiki: true → false", arg2 = MessageKind.NOTE),
        case(arg1 = "[отклонение] настройки: has_wiki: true → false", arg2 = MessageKind.DEVIATION),
    ) { expected, kind ->
        shouldReturnTest(expected) {
            result.toMessageLine(makeMessage(kind))
        }
    }

    shouldReturnTest(expected = "[ok] настройки") {
        result.toOkLine()
    }
})
