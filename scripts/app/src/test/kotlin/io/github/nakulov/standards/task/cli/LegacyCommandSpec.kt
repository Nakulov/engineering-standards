package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class LegacyCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    val start = mockk<Command>()
    val workspace = mockk<WorkspaceComponent> {
        every { getCommands() } returns mapOf(START to start)
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val console = mockk<Console>()
    val command = LegacyCommand(
        name = START,
        usage = START_USAGE,
        component = component,
        console = console,
    )
    command.context { obj = directory }

    given(name = "аргументы с опциями прежней команды") {
        justRun { start.run(args = makeStartArgs(), console = console) }
        `when` {
            command.parse(makeStartArgs())
            then {
                verifySequence {
                    component.createWorkspace(match { module -> module.directory == directory })
                    workspace.getCommands()
                    start.run(args = makeStartArgs(), console = console)
                }
            }
        }
    }
})
