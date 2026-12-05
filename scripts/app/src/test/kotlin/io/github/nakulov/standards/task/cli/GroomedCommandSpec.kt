package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GroomedCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { getTask(GROOMED_COMMAND_ISSUE) } returns makeGroomedCommandTask()
    }
    val executor = mockk<ActionExecutor>()
    val console = mockk<Console> {
        justRun { line(GROOMED_COMMAND_NOTE) }
    }
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = GroomedCommand(component, console)
    command.context { obj = directory }

    given(name = "номер задачи") {
        `when` {
            command.parse(makeGroomedArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getTask(GROOMED_COMMAND_ISSUE)
                    workspace.getActionExecutor()
                    console.line(GROOMED_COMMAND_NOTE)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы groomed: ${case.arg1}" },
        case(arg1 = makeNoGroomedArgs()),
        case(arg1 = makeWordGroomedArgs()),
        case(arg1 = makeExtraGroomedArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
