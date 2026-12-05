package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.shouldThrowTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class DoneCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeDevDoneCommandWorkspace()
    }
    val executor = mockk<ActionExecutor>()
    val console = mockk<Console>(relaxUnitFun = true)
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = DoneCommand(component, console)
    command.context { obj = directory }

    given(name = "без аргументов: решение ядра через runDecision") {
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeNoDoneArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    workspace.getActionExecutor()
                    console.error(DONE_COMMAND_NOT_TASK_TEXT)
                }
            }
        }
    }

    given(name = "слитый PR ветки задачи: действия решения исполняются по порядку") {
        val actions = makeDoneCommandActions()
        every { source.getWorkspace() } returns makeTaskDoneCommandWorkspace()
        every { source.findPullRequest(DONE_COMMAND_BRANCH) } returns makeMergedDoneCommandPullRequest()
        every { source.getTask(DONE_COMMAND_ISSUE) } returns makeClosedDoneCommandTask()
        justRun { executor.perform(any()) }
        `when` {
            command.parse(makeNoDoneArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(DONE_COMMAND_BRANCH)
                    source.getTask(DONE_COMMAND_ISSUE)
                    workspace.getActionExecutor()
                    actions.forEach { action ->
                        executor.perform(action)
                        console.line(action.report())
                    }
                }
            }
        }
    }

    // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
    shouldThrowTest<UsageError> {
        command.parse(makeExtraDoneArgs())
    }
})
