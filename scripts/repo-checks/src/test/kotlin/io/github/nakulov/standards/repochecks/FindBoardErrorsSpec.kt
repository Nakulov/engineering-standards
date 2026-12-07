package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class FindBoardErrorsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "раздел: «${case.arg2}», статусы: ${case.arg3}" },
        case(
            arg1 = "все статусы в разделе, таблица после следующего заголовка не считается",
            arg2 = BOARD_WORKFLOW,
            arg3 = makeBacklogDoneStatuses(),
            arg4 = emptyList<String>(),
        ),
        case(
            arg1 = "статус из кода без строки в разделе",
            arg2 = BOARD_WORKFLOW,
            arg3 = makeBacklogGroomedDoneStatuses(),
            arg4 = makeGroomedUndocumentedErrors(),
        ),
        case(
            arg1 = "строка раздела без статуса в коде",
            arg2 = BOARD_WORKFLOW,
            arg3 = makeBacklogStatuses(),
            arg4 = makeDoneUnknownErrors(),
        ),
        case(
            arg1 = "раздела нет — все статусы без строки",
            arg2 = BOARD_WORKFLOW_WITHOUT_SECTION,
            arg3 = makeBacklogDoneStatuses(),
            arg4 = makeAllUndocumentedErrors(),
        ),
        case(
            arg1 = "сначала статусы без строки, потом строки без статуса",
            arg2 = BOARD_WORKFLOW_ONLY_BACKLOG,
            arg3 = makeDoneStatuses(),
            arg4 = makeUndocumentedThenUnknownErrors(),
        ),
    ) { name, workflow, statuses, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            findBoardErrors(workflow, statuses)
        }
    }

    // Вне стандарта: тест проверяет не функцию, а файлы репозитория — раздел «Доска» docs/workflow.md против
    // Status из :core: новый или переименованный статус без строки в документе иначе молча расходится с ним.
    shouldReturnTest(
        expected = emptyList<String>(),
        options = TestOptions(name = "раздел «Доска» репозитория совпадает со Status"),
    ) {
        findRepoBoardErrors()
    }
})
