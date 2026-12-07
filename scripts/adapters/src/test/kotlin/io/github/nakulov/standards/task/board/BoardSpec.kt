package io.github.nakulov.standards.task.board

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.pause.Pause
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class BoardSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub> {
        every { read(makeRepoArgs()) } returns "owner\trepo"
        every { read(makeProjectsArgs()) } returns PROJECTS_JSON
    }
    val pause = mockk<Pause> {
        justRun { sleep(millis = any()) }
    }
    val board = Board(gitHub, pause)

    shouldReturnTest(makeItem()) {
        every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    shouldReturnTest(makeItemWithoutStatus()) {
        every { gitHub.read(makeItemArgs()) } returns NO_STATUS_ITEMS_JSON
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
        every { gitHub.read(makeItemArgs()) } returns NO_ITEMS_JSON
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_BOARDS_MESSAGE) {
        every { gitHub.read(makeItemArgs()) } returns TWO_ITEMS_JSON
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    given(name = "смена статуса по имени") {
        every { gitHub.write(makeMoveArgs()) } returns ""
        `when` {
            board.move(item = makeItem(), status = Status.IN_PROGRESS.title)
            then {
                verifySequence { gitHub.write(makeMoveArgs()) }
            }
        }
    }

    given(name = "добавление: видна с первой проверки") {
        every { gitHub.write(makeAddArgs()) } returns ""
        every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
        every { gitHub.readPages(ITEMS_PATH) } returns VISIBLE_NODES_JSON
        `when` {
            val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
            then {
                item shouldBe makeItem()
                verifySequence {
                    gitHub.read(makeRepoArgs())
                    gitHub.read(makeProjectsArgs())
                    gitHub.write(makeAddArgs())
                    gitHub.read(makeItemArgs())
                    gitHub.readPages(ITEMS_PATH)
                }
            }
        }
    }

    given(name = "добавление: задача уже на доске, видна с третьей проверки") {
        every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = "gh: HTTP 422")
        every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
        every {
            gitHub.readPages(ITEMS_PATH)
        } returnsMany listOf(
            HIDDEN_NODES_JSON,
            HIDDEN_NODES_JSON,
            VISIBLE_NODES_JSON,
        )
        `when` {
            val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
            then {
                item shouldBe makeItem()
                verifySequence {
                    gitHub.read(makeRepoArgs())
                    gitHub.read(makeProjectsArgs())
                    gitHub.write(makeAddArgs())
                    gitHub.read(makeItemArgs())
                    gitHub.readPages(ITEMS_PATH)
                    pause.sleep(millis = VISIBILITY_PAUSE)
                    gitHub.readPages(ITEMS_PATH)
                    pause.sleep(millis = VISIBILITY_PAUSE)
                    gitHub.readPages(ITEMS_PATH)
                }
            }
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = INVISIBLE_MESSAGE) {
        every { gitHub.write(makeAddArgs()) } returns ""
        every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
        every { gitHub.readPages(ITEMS_PATH) } returns HIDDEN_NODES_JSON
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = FORBIDDEN_MESSAGE) {
        every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = FORBIDDEN_MESSAGE)
        every { gitHub.read(makeItemArgs()) } returns NO_ITEMS_JSON
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = NO_BOARD_MESSAGE) {
        every { gitHub.read(makeProjectsArgs()) } returns NO_PROJECTS_JSON
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_LINKED_BOARDS_MESSAGE) {
        every { gitHub.read(makeProjectsArgs()) } returns TWO_PROJECTS_JSON
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldReturnTest(makeItem()) {
        every { gitHub.read(makeProjectsArgs()) } returns ORG_PROJECTS_JSON
        every { gitHub.write(makeOrgAddArgs()) } returns ""
        every { gitHub.read(makeItemArgs()) } returns ITEMS_JSON
        every { gitHub.readPages(ORG_ITEMS_PATH) } returns VISIBLE_NODES_JSON
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = MISSING_STATUS_MESSAGE) {
        board.move(item = makeItem(), status = "Testing")
    }
})
