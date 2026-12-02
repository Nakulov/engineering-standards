package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class AdapterActionExecutorSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHubActionHandler>()
    val executor = AdapterActionExecutor(gitHub)

    given(name = "действие области GitHub") {
        justRun { gitHub.perform(makeMove()) }
        `when` {
            executor.perform(makeMove())
            then {
                verifySequence { gitHub.perform(makeMove()) }
            }
        }
    }

    given(name = "обработчик упал") {
        val failure = makeMoveFailure()
        every { gitHub.perform(makeMove()) } throws failure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                executor.perform(makeMove())
            }
            then {
                error shouldBeSameInstanceAs failure
            }
        }
    }

    given(name = "действие области без обработчика") {
        val action = mockk<Action> {
            every { describe() } returns UNKNOWN_DESCRIPTION
        }
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNKNOWN_AREA_MESSAGE) {
            executor.perform(action)
        }
    }
})
