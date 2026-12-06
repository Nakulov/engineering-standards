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

class NewCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { findFileText(NEW_COMMAND_TEMPLATE_PATH) } returns NEW_COMMAND_TEMPLATE
        every { findFileText(NEW_COMMAND_BODY_PATH) } returns NEW_COMMAND_BODY
    }
    val executor = mockk<ActionExecutor> {
        every { perform(any()) } returns NEW_COMMAND_RESULT
    }
    val console = mockk<Console>(relaxUnitFun = true)
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = NewCommand(component, console)
    command.context { obj = directory }

    withGivens(
        nameFn = { case -> "новая задача: ${case.arg1}" },
        case(
            arg1 = makeNewCommandArgs(),
            arg2 = makeNewCommandAction(),
            arg3 = NEW_COMMAND_REPORT,
        ),
        case(
            arg1 = makeLinkedNewCommandArgs(),
            arg2 = makeLinkedNewCommandAction(),
            arg3 = NEW_COMMAND_LINKED_REPORT,
        ),
    ) { args, action, report ->
        `when` {
            command.parse(args)
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.findFileText(NEW_COMMAND_TEMPLATE_PATH)
                    source.findFileText(NEW_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    executor.perform(action)
                    console.line(report)
                    console.line(NEW_COMMAND_RESULT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы new: ${case.arg1}" },
        case(arg1 = makeNoNewCommandArgs()),
        case(arg1 = makeUntitledNewCommandArgs()),
        case(arg1 = makeNoBodyNewCommandArgs()),
        case(arg1 = makeWordParentNewCommandArgs()),
        case(arg1 = makeWordBlockerNewCommandArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
