package io.github.nakulov.standards.task.setup

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class SetupRunnerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val facts = mockk<FactSource> {
        every { getEnvironment() } returns makeReadyEnvironment()
    }
    val executor = mockk<ActionExecutor> {
        every { perform(any()) } returns null
    }
    val console = mockk<Console> {
        justRun { line(any()) }
        justRun { error(any()) }
    }
    val step = mockk<SetupStep>()
    val runner = SetupRunner(
        facts = facts,
        steps = listOf(step),
        executor = executor,
        console = console,
    )

    given(name = "нет прав администратора") {
        every { facts.getEnvironment() } returns makeNotAdminEnvironment()
        `when` {
            val result = shouldThrow<ProgramResult> {
                runner.run(SetupMode.CHECK)
            }
            then {
                result.statusCode shouldBe 1
                verifySequence { console.error(NOT_ADMIN_MESSAGE) }
                confirmVerified(step)
            }
        }
    }

    given(name = "подтверждение: удаляющее действие выполняется") {
        every { step.decide(facts) } returnsMany listOf(makeDestructiveActionResult(), makeEmptyResult())
        `when` {
            val code = runner.run(SetupMode.CONFIRM)
            then {
                code shouldBe 0
                verifySequence {
                    step.decide(facts)
                    executor.perform(makeDestructiveAction())
                    console.line(CONFIRMED_LINE)
                    step.decide(facts)
                }
            }
        }
    }

    given(name = "отклонение в первом шаге: следующий шаг выполняется") {
        val next = mockk<SetupStep> {
            every { decide(facts) } returns makeEmptyResult()
        }
        // Порядок вывода — порядок шагов; отклонение не останавливает следующий шаг.
        val twoSteps = SetupRunner(
            facts = facts,
            steps = listOf(step, next),
            executor = executor,
            console = console,
        )
        every { step.decide(facts) } returns makeDeviationResult()
        `when` {
            val code = twoSteps.run(SetupMode.CHECK)
            then {
                code shouldBe 1
                verifySequence {
                    step.decide(facts)
                    console.line(DEVIATION_MESSAGE_LINE)
                    next.decide(facts)
                    console.line(OK_LINE)
                }
            }
        }
    }

    given(name = "сверка: действие и заметка — один проход без выполнения") {
        every { step.decide(facts) } returns makeSafeActionResult()
        `when` {
            val code = runner.run(SetupMode.CHECK)
            then {
                code shouldBe 1
                verifySequence {
                    step.decide(facts)
                    console.line(DEVIATION_LINE)
                    console.line(NOTE_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: действие выполнено, второй проход пуст") {
        every { step.decide(facts) } returnsMany listOf(makeSafeActionResult(), makeEmptyResult())
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 0
                verifySequence {
                    step.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    step.decide(facts)
                }
            }
        }
    }

    given(name = "применение: удаляющее действие без --confirm не зацикливает") {
        every { step.decide(facts) } returns makeDestructiveActionResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    step.decide(facts)
                    console.line(NEEDS_CONFIRM_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: отклонение, которое исправляет человек") {
        every { step.decide(facts) } returns makeDeviationResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    step.decide(facts)
                    console.line(DEVIATION_MESSAGE_LINE)
                }
            }
        }
    }

    given(name = "шаг не сходится за 3 прохода") {
        every { step.decide(facts) } returns makeSafeActionResult()
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                runner.run(SetupMode.APPLY)
            }
            then {
                error.message shouldBe NOT_CONVERGED_MESSAGE
                // Строки первого прохода в следующих не повторяются.
                verifySequence {
                    step.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    step.decide(facts)
                    executor.perform(makeSafeAction())
                    step.decide(facts)
                    executor.perform(makeSafeAction())
                }
            }
        }
    }
})
