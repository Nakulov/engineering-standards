package io.github.nakulov.standards.task.cli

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
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class UpdateCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { getUpdateFacts() } returns makeNewerUpdateCommandFacts()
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
    val command = UpdateCommand(component, console)
    command.context { obj = directory }

    given(name = "версия новее установленной: действие и отчёт") {
        every { executor.perform(makeUpdateCommandInstall()) } returns null
        `when` {
            command.parse(emptyList())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getUpdateFacts()
                    workspace.getActionExecutor()
                    executor.perform(makeUpdateCommandInstall())
                    console.line(UPDATE_COMMAND_REPORT)
                }
            }
        }
    }

    given(name = "установлена последняя: заметка без действий") {
        every { source.getUpdateFacts() } returns makeCurrentUpdateCommandFacts()
        `when` {
            command.parse(emptyList())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getUpdateFacts()
                    workspace.getActionExecutor()
                    console.line(UPDATE_COMMAND_NOTE)
                }
            }
        }
    }

    // Наследник UsageError: TaskLauncher переводит его в одну строку stderr и код 2.
    shouldThrowTest<UsageError> {
        command.parse(makeExtraUpdateArgs())
    }
})
