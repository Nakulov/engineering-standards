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
import io.github.nakulov.standards.task.release.CheckState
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
        every { getCheckState(RELEASE_COMMAND_COMMIT) } returns CheckState.SUCCESS
        every { findFileText(RELEASE_COMMAND_NOTES_PATH) } returns RELEASE_COMMAND_NOTES
    }
    val executor = mockk<ActionExecutor> {
        every { perform(makeCommandReleaseTag()) } returns null
    }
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

    given(name = "выпуск") {
        `when` {
            command.parse(makeReleaseArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getReleaseHistory()
                    source.getCheckState(RELEASE_COMMAND_COMMIT)
                    source.findFileText(RELEASE_COMMAND_NOTES_PATH)
                    workspace.getActionExecutor()
                    executor.perform(makeCommandReleaseTag())
                    console.line(RELEASE_COMMAND_REPORT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы release: ${case.arg1}" },
        case(arg1 = makeNoReleaseArgs()),
        case(arg1 = makeDraftWithVersionArgs()),
        case(arg1 = makeVersionOnlyArgs()),
        case(arg1 = makeNotesOnlyArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
