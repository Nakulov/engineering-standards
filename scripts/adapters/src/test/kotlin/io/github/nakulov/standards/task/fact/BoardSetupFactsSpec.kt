package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class BoardSetupFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val fileSystem = makeFactsFileSystem()
    val facts = BoardSetupFacts(gitHub, launch = makeFactsLaunch(fileSystem))

    // Доски владельца не заглушены: их запрос уронил бы тест.
    given(name = "связанные доски на двух страницах — доски владельца не читаются") {
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_LINKED_PAGES
        every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
        shouldReturnTest(makeLinkedBoardsFacts()) {
            facts.getBoard()
        }
    }

    given(name = "связанных досок нет — доски владельца прочитаны") {
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_NO_LINKED_PAGES
        every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
        every { gitHub.read(makeOwnerBoardsArgs()) } returns BOARD_FACTS_OWNER_PAGES
        shouldReturnTest(makeFreshCopyOwnerFacts()) {
            facts.getBoard()
        }
    }

    withGivens(
        nameFn = { case -> "связанных досок нет, доски владельца: ${case.arg1}" },
        case(
            arg1 = "две страницы — кандидаты со всех",
            arg2 = BOARD_FACTS_OWNER_TWO_PAGES,
            arg3 = makeTwoPagesOwnerFacts(),
        ),
        case(
            arg1 = "владельца нет — кандидатов нет",
            arg2 = BOARD_FACTS_NO_OWNER_PAGES,
            arg3 = makeNoOwnerBoardsFacts(),
        ),
    ) { name, response, expected ->
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_NO_LINKED_PAGES
        every { gitHub.read(makeBoardTemplateArgs()) } returns BOARD_FACTS_TEMPLATE
        every { gitHub.read(makeOwnerBoardsArgs()) } returns response
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.getBoard()
        }
    }

    withGivens(
        nameFn = { case -> "доска-шаблон недоступна: ${case.arg1}" },
        case(arg1 = "доски с таким номером нет", arg2 = BOARD_FACTS_MISSING_TEMPLATE),
        case(arg1 = "владельца с таким логином нет", arg2 = BOARD_FACTS_MISSING_OWNER),
    ) { name, response ->
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_LINKED_PAGES
        every { gitHub.read(makeBoardTemplateArgs()) } returns response
        shouldThrowWithMessageTest<TaskError.Failure>(
            message = BOARD_FACTS_MISSING_TEMPLATE_MESSAGE,
            options = TestOptions(name),
        ) {
            facts.getBoard()
        }
    }

    given(name = "ответ досок не по DTO") {
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } returns BOARD_FACTS_BROKEN_PAGES
        shouldThrowExactlyTest<TaskError.Failure> {
            facts.getBoard()
        }
    }

    given(name = "gh не отвечает — ошибка проходит без обёртки") {
        makeFactsFile(
            fileSystem,
            path = BOARD_FACTS_TEMPLATE_PATH,
            text = BOARD_FACTS_TEMPLATE_TEXT,
        )
        every { gitHub.read(makeRepositoryBoardsArgs()) } throws TaskError.Failure(message = BOARD_FACTS_GH_FAILURE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_GH_FAILURE) {
            facts.getBoard()
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_NO_TEMPLATE_MESSAGE) {
        facts.getBoard()
    }

    given(name = "папка на месте board.yml — не читается") {
        makeFactsFolder(fileSystem, path = BOARD_FACTS_TEMPLATE_PATH)
        shouldThrowWithMessageTest<TaskError.Failure>(message = BOARD_FACTS_UNREADABLE_MESSAGE) {
            facts.getBoard()
        }
    }
})
