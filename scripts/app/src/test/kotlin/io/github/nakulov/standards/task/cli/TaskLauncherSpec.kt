package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.confirmVerified
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class TaskLauncherSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val root = mockk<RootCommand>()
    val console = mockk<Console>(relaxUnitFun = true)
    val launcher = TaskLauncher(
        root,
        console,
        isDebug = false,
    )

    given(name = "команда выполнена") {
        justRun { root.execute(makeTaskArgs()) }
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe 0
                verifySequence { root.execute(makeTaskArgs()) }
                confirmVerified(console)
            }
        }
    }

    given(name = "справка") {
        val error = makeHelpMessage()
        every { root.execute(makeTaskArgs()) } throws error
        every { root.getFormattedHelp(error) } returns PRINTED_HELP
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe 0
                verifySequence { console.line(PRINTED_HELP) }
            }
        }
    }

    given(name = "ошибка разбора") {
        val error = makeUsageError()
        every { root.execute(makeTaskArgs()) } throws error
        every { root.getFormattedHelp(error) } returns USAGE_HELP
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe 2
                verifySequence { console.error(USAGE_LINE) }
            }
        }
    }

    given(name = "команда вернула свой код") {
        every { root.execute(makeTaskArgs()) } throws makeProgramResult()
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe PROGRAM_RESULT_CODE
                confirmVerified(console)
            }
        }
    }

    withGivens(
        nameFn = { case -> "ошибка команды: ${case.arg2}" },
        case(arg1 = makeRefusal(), arg2 = REFUSAL_MESSAGE, arg3 = 1),
        case(arg1 = makeCommandFailure(), arg2 = COMMAND_FAILURE_MESSAGE, arg3 = 2),
    ) { error, line, expected ->
        every { root.execute(makeTaskArgs()) } throws error
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe expected
                verifySequence { console.error(line) }
            }
        }
    }

    given(name = "сбой скрипта") {
        every { root.execute(makeTaskArgs()) } throws makeScriptFailure()
        `when` {
            val code = launcher.run(makeTaskArgs())
            then {
                code shouldBe 2
                verifySequence { console.error(FAILURE_LINE) }
            }
        }
    }

    given(name = "сбой скрипта при TASK_DEBUG=1") {
        val debugLauncher = TaskLauncher(
            root,
            console,
            isDebug = true,
        )
        every { root.execute(makeTaskArgs()) } throws makeScriptFailure()
        `when` {
            val code = debugLauncher.run(makeTaskArgs())
            then {
                code shouldBe 2
                verifySequence {
                    console.error(FAILURE_LINE)
                    console.error(FAILURE_TRACE)
                }
            }
        }
    }
})
