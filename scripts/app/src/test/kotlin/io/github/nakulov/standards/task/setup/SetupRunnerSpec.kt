package io.github.nakulov.standards.task.setup

import com.github.ajalt.clikt.core.ProgramResult
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.Setup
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
        justRun { perform(any()) }
    }
    val console = mockk<Console> {
        justRun { line(any()) }
        justRun { error(any()) }
    }
    val legacy = mockk<Setup.Step> {
        every { this@mockk.run(any()) } returns emptyList()
    }
    val core = mockk<SetupStep>()
    // Прежний шаг раньше шага ядра: порядок вывода — порядок элементов.
    val runner = SetupRunner(
        facts = facts,
        entries = listOf(SetupEntry.Legacy(legacy), SetupEntry.Core(core)),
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
                confirmVerified(legacy, core)
            }
        }
    }

    withGivens(
        nameFn = { case -> "прежний шаг и пустой шаг ядра, режим: ${case.arg1}" },
        case(arg1 = SetupMode.CHECK, arg2 = makeLegacyCheckMode()),
        case(arg1 = SetupMode.APPLY, arg2 = makeLegacyApplyMode()),
        case(arg1 = SetupMode.CONFIRM, arg2 = makeLegacyConfirmMode()),
    ) { mode, legacyMode ->
        every { legacy.run(legacyMode) } returns listOf(makeLegacyFinding())
        every { core.decide(facts) } returns makeEmptyResult()
        `when` {
            val code = runner.run(mode)
            then {
                code shouldBe 0
                verifySequence {
                    legacy.run(legacyMode)
                    console.line(LEGACY_LINE)
                    core.decide(facts)
                    console.line(OK_LINE)
                }
            }
        }
    }

    given(name = "прежний шаг с отклонением") {
        every { legacy.run(makeLegacyCheckMode()) } returns listOf(makeLegacyDeviation())
        every { core.decide(facts) } returns makeEmptyResult()
        `when` {
            val code = runner.run(SetupMode.CHECK)
            then {
                code shouldBe 1
            }
        }
    }

    given(name = "сверка: действие и заметка — один проход без выполнения") {
        every { core.decide(facts) } returns makeSafeActionResult()
        `when` {
            val code = runner.run(SetupMode.CHECK)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(DEVIATION_LINE)
                    console.line(NOTE_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: действие выполнено, второй проход пуст") {
        every { core.decide(facts) } returnsMany listOf(makeSafeActionResult(), makeEmptyResult())
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 0
                verifySequence {
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    core.decide(facts)
                }
            }
        }
    }

    given(name = "применение: удаляющее действие без --confirm не зацикливает") {
        every { core.decide(facts) } returns makeDestructiveActionResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(NEEDS_CONFIRM_LINE)
                }
                confirmVerified(executor)
            }
        }
    }

    given(name = "применение: отклонение, которое исправляет человек") {
        every { core.decide(facts) } returns makeDeviationResult()
        `when` {
            val code = runner.run(SetupMode.APPLY)
            then {
                code shouldBe 1
                verifySequence {
                    core.decide(facts)
                    console.line(DEVIATION_MESSAGE_LINE)
                }
            }
        }
    }

    given(name = "шаг не сходится за 3 прохода") {
        every { core.decide(facts) } returns makeSafeActionResult()
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                runner.run(SetupMode.APPLY)
            }
            then {
                error.message shouldBe NOT_CONVERGED_MESSAGE
                // Строки первого прохода в следующих не повторяются.
                verifySequence {
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    console.line(FIXED_LINE)
                    console.line(NOTE_LINE)
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                    core.decide(facts)
                    executor.perform(makeSafeAction())
                }
            }
        }
    }
})
