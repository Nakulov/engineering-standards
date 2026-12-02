package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.ActionExecutor
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.confirmVerified
import io.mockk.justRun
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

    given(name = "действия с заметкой") {
        justRun { executor.execute(actions = makeActions(), isDryRun = false) }
        `when` {
            runDecision(
                makeProceedWithNote(),
                executor,
                console,
            )
            then {
                verifySequence {
                    console.line(NOTE)
                    executor.execute(actions = makeActions(), isDryRun = false)
                }
            }
        }
    }
})
