package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence
import kotlin.io.path.createDirectory

class TaskLauncherSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    val start = mockk<Command>()
    val workspace = mockk<WorkspaceComponent> {
        every { getCommands() } returns mapOf(START to start)
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val console = mockk<Console>(relaxUnitFun = true)
    val legacyStart = LegacyCommand(
        name = START,
        usage = START_USAGE,
        component = component,
        console = console,
    )
    val root = TaskCommand(launch = makeLaunch(directory), commands = setOf(legacyStart))
    val launcher = TaskLauncher(
        root,
        console,
        isDebug = false,
    )

    withGivens(
        nameFn = { case -> "аргументы корня: ${case.arg1}" },
        case(arg1 = makeNoDirectoryArgs(), arg2 = NO_DIRECTORY_LINE),
        case(arg1 = makeMissingDirectoryArgs(), arg2 = MISSING_DIRECTORY_LINE),
        case(arg1 = makeUnknownCommandArgs(), arg2 = UNKNOWN_COMMAND_LINE),
    ) { args, line ->
        `when` {
            val code = launcher.run(args)
            then {
                code shouldBe 2
                verifySequence { console.error(line) }
            }
        }
    }

    withGivens(
        nameFn = { case -> "справка: ${case.arg1}" },
        case(arg1 = makeNoArgs()),
        case(arg1 = makeHelpArgs()),
    ) { args ->
        `when` {
            val code = launcher.run(args)
            then {
                code shouldBe 0
                verifySequence { console.line(ROOT_HELP) }
            }
        }
    }

    given(name = "-C с относительной папкой") {
        val child = directory.resolve(CHILD_DIRECTORY)
            .createDirectory()
        justRun { start.run(args = makeStartArgs(), console = console) }
        `when` {
            val code = launcher.run(makeChildStartArgs())
            then {
                code shouldBe 0
                verifySequence {
                    component.createWorkspace(match { module -> module.directory == child })
                    workspace.getCommands()
                    start.run(args = makeStartArgs(), console = console)
                }
            }
        }
    }

    given(name = "прежняя команда отказала") {
        every {
            start.run(args = makeStartArgs(), console = console)
        } throws TaskError.Refusal(message = REFUSAL_MESSAGE)
        `when` {
            val code = launcher.run(makeStartCommandArgs())
            then {
                code shouldBe 1
                verifySequence { console.error(REFUSAL_MESSAGE) }
            }
        }
    }

    given(name = "сбой скрипта") {
        every { start.run(args = makeStartArgs(), console = console) } throws IllegalStateException(FAILURE_MESSAGE)
        `when` {
            val code = launcher.run(makeStartCommandArgs())
            then {
                code shouldBe 2
                verifySequence { console.error(FAILURE_LINE) }
            }
        }
    }
})
