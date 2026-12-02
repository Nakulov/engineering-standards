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
        every { listGraphql(query = any(), jq = any(), variables = makeRepoVariables()) } returns makeProjectRows()
    }
    val pause = mockk<Pause> {
        justRun { sleep(millis = any()) }
    }
    val board = Board(gitHub, pause)

    shouldReturnTest(makeItem()) {
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns emptyList()
        board.item(issue = ISSUE, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = SEVERAL_BOARDS_MESSAGE) {
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeTwoRows()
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
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
        every { gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ) } returns makeVisibleItems()
        `when` {
            val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
            then {
                item shouldBe makeItem()
                verifySequence {
                    gitHub.read(makeRepoArgs())
                    gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables())
                    gitHub.write(makeAddArgs())
                    gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables())
                    gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                }
            }
        }
    }

    given(name = "добавление: задача уже на доске, видна с третьей проверки") {
        every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = "gh: HTTP 422")
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
        every {
            gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
        } returnsMany listOf(makeHiddenItems(), makeHiddenItems(), makeVisibleItems())
        `when` {
            val item = board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
            then {
                item shouldBe makeItem()
                verifySequence {
                    gitHub.read(makeRepoArgs())
                    gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables())
                    gitHub.write(makeAddArgs())
                    gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables())
                    gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                    pause.sleep(millis = VISIBILITY_PAUSE)
                    gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                    pause.sleep(millis = VISIBILITY_PAUSE)
                    gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ)
                }
            }
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = INVISIBLE_MESSAGE) {
        every { gitHub.write(makeAddArgs()) } returns ""
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns makeItemRows()
        every { gitHub.listRest(path = ITEMS_PATH, jq = NODE_IDS_JQ) } returns makeHiddenItems()
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = FORBIDDEN_MESSAGE) {
        every { gitHub.write(makeAddArgs()) } throws TaskError.Failure(message = FORBIDDEN_MESSAGE)
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeVariables()) } returns emptyList()
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = NO_BOARD_MESSAGE) {
        every { gitHub.listGraphql(query = any(), jq = any(), variables = makeRepoVariables()) } returns emptyList()
        board.add(issue = ISSUE, databaseId = DATABASE_ID, nodeId = NODE_ID)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = MISSING_STATUS_MESSAGE) {
        board.move(item = makeItem(), status = "Testing")
    }
})
