package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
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

    val gitHub = mockk<GitHubActionHandler>()
    val console = mockk<Console>(relaxUnitFun = true)
    val executor = AdapterActionExecutor(gitHub, console)

    given(name = "два действия области GitHub") {
        justRun { gitHub.perform(makeMove()) }
        justRun { gitHub.perform(makeNextMove()) }
        `when` {
            executor.execute(actions = makeTwoMoves(), isDryRun = false)
            then {
                verifySequence {
                    gitHub.perform(makeMove())
                    console.line(MOVED_REPORT)
                    gitHub.perform(makeNextMove())
                    console.line(NEXT_MOVED_REPORT)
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
                confirmVerified(gitHub)
            }
        }
    }

    given(name = "второе действие упало") {
        val failure = makeMoveFailure()
        justRun { gitHub.perform(makeMove()) }
        every { gitHub.perform(makeNextMove()) } throws failure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                executor.execute(actions = makeTwoMoves(), isDryRun = false)
            }
            then {
                error shouldBeSameInstanceAs failure
                verifySequence {
                    gitHub.perform(makeMove())
                    console.line(MOVED_REPORT)
                    gitHub.perform(makeNextMove())
                }
            }
        }
    }

    given(name = "действие области без обработчика") {
        val action = mockk<Action> {
            every { describe() } returns UNKNOWN_DESCRIPTION
        }
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNKNOWN_AREA_MESSAGE) {
            executor.execute(actions = listOf(action), isDryRun = false)
        }
    }

    given(name = "пустой список действий") {
        `when` {
            executor.execute(actions = emptyList(), isDryRun = false)
            then {
                confirmVerified(gitHub, console)
            }
        }
    }
})
