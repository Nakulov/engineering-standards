package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class LegacySetupCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    val setup = mockk<Setup> {
        every { run(makeSetupArgs()) } returns SETUP_FAILING
    }
    val workspace = mockk<WorkspaceComponent> {
        every { getSetup() } returns setup
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = LegacySetupCommand(component)
    command.context { obj = directory }

    given(name = "setup --check с отклонениями") {
        `when` {
            val result = shouldThrow<ProgramResult> {
                command.parse(makeSetupArgs())
            }
            then {
                result.statusCode shouldBe SETUP_FAILING
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getSetup()
                    setup.run(makeSetupArgs())
                }
            }
        }
    }
})
