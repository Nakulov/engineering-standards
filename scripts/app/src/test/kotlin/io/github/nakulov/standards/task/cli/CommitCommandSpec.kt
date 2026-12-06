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
import io.mockk.mockk
import io.mockk.verifySequence

class CommitCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { findFileText(COMMIT_COMMAND_PATH) } returns COMMIT_COMMAND_TEXT
        every { getAddedPaths(COMMIT_COMMAND_ADDED_BASE) } returns emptyList()
        every { getWorkspace() } returns makeCommitCommandWorkspace()
    }
    val executor = mockk<ActionExecutor> {
        every { perform(any()) } returns null
    }
    val console = mockk<Console>(relaxUnitFun = true)
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = CommitCommand(component, console)
    command.context { obj = directory }

    withGivens(
        nameFn = { case -> "коммит: ${case.arg1}" },
        case(arg1 = makeCommitCommandArgs()),
        case(arg1 = makeRelativeCommitCommandArgs()),
    ) { args ->
        `when` {
            command.parse(args)
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.findFileText(COMMIT_COMMAND_PATH)
                    source.getAddedPaths(COMMIT_COMMAND_ADDED_BASE)
                    source.getWorkspace()
                    workspace.getActionExecutor()
                    executor.perform(makeCommitCommandAction())
                    console.line(COMMIT_COMMAND_REPORT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы commit: ${case.arg1}" },
        case(arg1 = makeNoCommitCommandArgs()),
        case(arg1 = makeValuelessCommitCommandArgs()),
        case(arg1 = makeExtraCommitCommandArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
