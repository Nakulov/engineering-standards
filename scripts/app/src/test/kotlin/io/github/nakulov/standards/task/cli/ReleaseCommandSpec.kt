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

class ReleaseCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { getReleaseHistory() } returns makeCommandReleaseHistory()
    }
    val executor = mockk<ActionExecutor>()
    val console = mockk<Console> {
        justRun { line(any()) }
    }
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = ReleaseCommand(component, console)
    command.context { obj = directory }

    given(name = "черновик") {
        `when` {
            command.parse(makeDraftArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getReleaseHistory()
                    workspace.getActionExecutor()
                    console.line(RELEASE_COMMAND_LAST)
                    console.line(RELEASE_COMMAND_NEXT)
                    console.line(RELEASE_COMMAND_CHANGE)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы release: ${case.arg1}" },
        case(arg1 = makeNoReleaseArgs()),
        case(arg1 = makeDraftWithVersionArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
