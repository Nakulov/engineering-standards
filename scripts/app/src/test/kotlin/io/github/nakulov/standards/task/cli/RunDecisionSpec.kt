package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.ActionExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class RunDecisionSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val executor = mockk<ActionExecutor>()
    val console = mockk<Console>(relaxUnitFun = true)

    given(name = "отказ") {
        `when` {
            val result = shouldThrow<ProgramResult> {
                runDecision(
                    makeRefused(),
                    executor,
                    console,
                )
            }
            then {
                result.statusCode shouldBe 1
                verifySequence { console.error(REFUSED_TEXT) }
                confirmVerified(executor)
            }
        }
    }

    given(name = "два действия с заметкой") {
        every { executor.perform(makeMove()) } returns null
        every { executor.perform(makeNextMove()) } returns null
        `when` {
            runDecision(
                makeProceedWithNote(),
                executor,
                console,
            )
            then {
                verifySequence {
                    console.line(NOTE)
                    executor.perform(makeMove())
                    console.line(MOVED_REPORT)
                    executor.perform(makeNextMove())
                    console.line(NEXT_MOVED_REPORT)
                }
            }
        }
    }

    given(name = "действие с итогом: итог — строкой после report()") {
        every { executor.perform(makeMove()) } returns DECISION_RESULT
        every { executor.perform(makeNextMove()) } returns null
        `when` {
            runDecision(
                makeProceed(),
                executor,
                console,
            )
            then {
                verifySequence {
                    executor.perform(makeMove())
                    console.line(MOVED_REPORT)
                    console.line(DECISION_RESULT)
                    executor.perform(makeNextMove())
                    console.line(NEXT_MOVED_REPORT)
                }
            }
        }
    }

    given(name = "второе действие упало") {
        val failure = makeMoveFailure()
        every { executor.perform(makeMove()) } returns null
        every { executor.perform(makeNextMove()) } throws failure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                runDecision(
                    makeProceed(),
                    executor,
                    console,
                )
            }
            then {
                error shouldBeSameInstanceAs failure
                verifySequence {
                    executor.perform(makeMove())
                    console.line(MOVED_REPORT)
                    executor.perform(makeNextMove())
                }
            }
        }
    }
})
