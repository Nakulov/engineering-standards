package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class BoardFactsSpec : BehaviorSpec({
    shouldReturnTest(
        expected = makeBoardTemplateAddress(),
        options = TestOptions(name = "board.yml: комментарий и пустая строка пропускаются"),
    ) {
        BoardFacts.parseBoardTemplate(text = BOARD_YML_TEXT, file = BOARD_YML_FILE)
    }

    withGivens(
        nameFn = { case -> "сломанный board.yml: ${case.arg1}" },
        case(arg1 = "нет owner", arg2 = BOARD_YML_NO_OWNER_TEXT),
        case(arg1 = "number не число", arg2 = BOARD_YML_BAD_NUMBER_TEXT),
    ) { name, text ->
        shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_YML_MESSAGE, options = TestOptions(name)) {
            BoardFacts.parseBoardTemplate(text, file = BOARD_YML_FILE)
        }
    }

    withGivens(
        nameFn = { case -> "доска: ${case.arg1}" },
        case(
            arg1 = "связано две доски",
            arg2 = makeTwoLinkedBoardsFacts(),
            arg3 = makeTwoLinkedBoardsResult(),
        ),
        case(
            arg1 = "доски нет — копия шаблона",
            arg2 = makeNoBoardFacts(),
            arg3 = makeCopyBoardResult(),
        ),
        case(
            arg1 = "прерванный запуск: одна пустая несвязанная копия — связь",
            arg2 = makeFreshCopyFacts(),
            arg3 = makeLinkBoardResult(),
        ),
        case(
            arg1 = "две несвязанные копии",
            arg2 = makeTwoCopiesFacts(),
            arg3 = makeTwoCopiesResult(),
        ),
        case(
            arg1 = "несвязанная копия с карточками",
            arg2 = makeCopyWithItemsFacts(),
            arg3 = makeCopyWithItemsResult(),
        ),
        case(
            arg1 = "шаблон среди досок владельца — не кандидат",
            arg2 = makeTemplateAmongOwnedFacts(),
            arg3 = makeCopyBoardResult(),
        ),
        case(
            arg1 = "«my-service old» — не кандидат",
            arg2 = makeSimilarTitleFacts(),
            arg3 = makeCopyBoardResult(),
        ),
        case(
            arg1 = "связана с другим репозиторием — не кандидат",
            arg2 = makeLinkedElsewhereFacts(),
            arg3 = makeCopyBoardResult(),
        ),
        case(
            arg1 = "нет поля Status — одно отклонение",
            arg2 = makeNoStatusFieldFacts(),
            arg3 = makeNoStatusFieldResult(),
        ),
        case(
            arg1 = "нет статусов стандарта — весь список",
            arg2 = makeMissingStatusesFacts(),
            arg3 = makeMissingStatusesResult(),
        ),
        case(
            arg1 = "лишний статус — заметка",
            arg2 = makeExtraStatusFacts(),
            arg3 = makeExtraStatusResult(),
        ),
        case(
            arg1 = "выключен workflow шаблона",
            arg2 = makeDisabledWorkflowFacts(),
            arg3 = makeDisabledWorkflowResult(),
        ),
        case(
            arg1 = "всё совпадает",
            arg2 = makeMatchingBoardFacts(),
            arg3 = makeMatchingBoardResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideBoardSetup()
        }
    }
})
