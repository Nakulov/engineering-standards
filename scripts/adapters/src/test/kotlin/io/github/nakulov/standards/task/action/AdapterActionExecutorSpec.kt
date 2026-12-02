package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.Issues
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class AdapterActionExecutorSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val issues = mockk<Issues> {
        every { nodeId(ISSUE) } returns NODE_ID
        every { nodeId(NEXT_ISSUE) } returns NEXT_NODE_ID
    }
    val board = mockk<Board> {
        every { item(issue = ISSUE, nodeId = NODE_ID) } returns makeItem()
        every { item(issue = NEXT_ISSUE, nodeId = NEXT_NODE_ID) } returns makeNextItem()
    }
    val console = mockk<Console>(relaxUnitFun = true)
    val executor = AdapterActionExecutor(
        issues,
        board,
        console,
    )

    given(name = "перевод карточки") {
        justRun { board.move(makeItem(), status = IN_PROGRESS) }
        `when` {
            executor.execute(actions = makeMoveToInProgress(), isDryRun = false)
            then {
                verifySequence {
                    issues.nodeId(ISSUE)
                    board.item(issue = ISSUE, nodeId = NODE_ID)
                    board.move(makeItem(), status = IN_PROGRESS)
                    console.line(MOVED_REPORT)
                }
            }
        }
    }

    given(name = "--dry-run") {
        `when` {
            executor.execute(actions = makeTwoMoves(), isDryRun = true)
            then {
                verifySequence {
                    console.line(MOVE_DESCRIPTION)
                    console.line(NEXT_MOVE_DESCRIPTION)
                }
                confirmVerified(issues, board)
            }
        }
    }

    given(name = "второе действие упало") {
        val failure = makeMoveFailure()
        justRun { board.move(makeItem(), status = IN_PROGRESS) }
        every { board.move(makeNextItem(), status = DONE) } throws failure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                executor.execute(actions = makeTwoMoves(), isDryRun = false)
            }
            then {
                error shouldBeSameInstanceAs failure
                verifySequence {
                    issues.nodeId(ISSUE)
                    board.item(issue = ISSUE, nodeId = NODE_ID)
                    board.move(makeItem(), status = IN_PROGRESS)
                    console.line(MOVED_REPORT)
                    issues.nodeId(NEXT_ISSUE)
                    board.item(issue = NEXT_ISSUE, nodeId = NEXT_NODE_ID)
                    board.move(makeNextItem(), status = DONE)
                }
            }
        }
    }

    given(name = "пустой список действий") {
        `when` {
            executor.execute(actions = emptyList(), isDryRun = false)
            then {
                confirmVerified(issues, board, console)
            }
        }
    }
})
