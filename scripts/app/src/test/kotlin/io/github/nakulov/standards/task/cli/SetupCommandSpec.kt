package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.MutuallyExclusiveGroupException
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.github.nakulov.standards.task.setup.SetupRunner
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class SetupCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    val runner = mockk<SetupRunner>()
    val workspace = mockk<WorkspaceComponent> {
        every { getSetupRunner() } returns runner
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = SetupCommand(component)
    command.context { obj = directory }

    withGivens(
        nameFn = { case -> "аргументы setup: ${case.arg1}" },
        case(arg1 = makeNoSetupArgs(), arg2 = SetupMode.APPLY),
        case(arg1 = makeCheckArgs(), arg2 = SetupMode.CHECK),
        case(arg1 = makeConfirmArgs(), arg2 = SetupMode.CONFIRM),
    ) { args, mode ->
        every { runner.run(mode) } returns 0
        `when` {
            command.parse(args)
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getSetupRunner()
                    runner.run(mode)
                }
            }
        }
    }

    given(name = "сверка с отклонениями") {
        every { runner.run(SetupMode.CHECK) } returns SETUP_DEVIATION
        `when` {
            val result = shouldThrow<ProgramResult> {
                command.parse(makeCheckArgs())
            }
            then {
                result.statusCode shouldBe SETUP_DEVIATION
            }
        }
    }

    // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
    shouldThrowExactlyTest<MutuallyExclusiveGroupException> {
        command.parse(makeBothFlagsArgs())
    }
})
