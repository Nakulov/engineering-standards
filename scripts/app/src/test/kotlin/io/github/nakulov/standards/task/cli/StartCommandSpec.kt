package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.context
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowExactlyTest
import io.github.nakulov.kotestkit.shouldThrowTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceComponent
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class StartCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    // Задача закрыта — решение отказывает: проверяется разбор в запрос, а не решение.
    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeStartCommandWorkspace()
        every { getTask(START_COMMAND_ISSUE) } returns makeClosedStartCommandTask()
        every { getBranch(START_COMMAND_BRANCH) } returns makeAbsentStartCommandBranch()
        every { getBranch(START_COMMAND_LONG_BRANCH) } returns makeAbsentLongStartCommandBranch()
        every { getBranch(START_COMMAND_FROM) } returns makePushedFromStartCommandBranch()
        every { getCopy(START_COMMAND_SLUG) } returns makeAbsentStartCommandCopy()
        every { getIncludedFiles() } returns makeNoStartCommandIncluded()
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
    val command = StartCommand(component, console)
    command.context { obj = directory }

    withGivens(
        nameFn = { case -> "ветка ${case.arg2} здесь" },
        case(arg1 = makeHereStartArgs(), arg2 = START_COMMAND_BRANCH),
        case(arg1 = makeLongStartArgs(), arg2 = START_COMMAND_LONG_BRANCH),
    ) { args, branch ->
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(args)
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.getTask(START_COMMAND_ISSUE)
                    source.getBranch(branch)
                    workspace.getActionExecutor()
                    console.error(START_COMMAND_CLOSED_TEXT)
                }
            }
        }
    }

    given(name = "--from long-ветка") {
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeFromStartArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.getTask(START_COMMAND_ISSUE)
                    source.getBranch(START_COMMAND_BRANCH)
                    source.getBranch(START_COMMAND_FROM)
                    workspace.getActionExecutor()
                    console.error(START_COMMAND_CLOSED_TEXT)
                }
            }
        }
    }

    given(name = "--worktree, задача закрыта: путь копии не печатается") {
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeWorktreeStartArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.getTask(START_COMMAND_ISSUE)
                    source.getBranch(START_COMMAND_BRANCH)
                    source.getCopy(START_COMMAND_SLUG)
                    source.getIncludedFiles()
                    workspace.getActionExecutor()
                    console.error(START_COMMAND_CLOSED_TEXT)
                }
            }
        }
    }

    given(name = "--with-changes, правки в рабочей папке: решение проверяет задачу") {
        every { source.getWorkspace() } returns makeDirtyStartCommandWorkspace()
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeCarryStartArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.getTask(START_COMMAND_ISSUE)
                    source.getBranch(START_COMMAND_BRANCH)
                    workspace.getActionExecutor()
                    console.error(START_COMMAND_CLOSED_TEXT)
                }
            }
        }
    }

    given(name = "--worktree, задача в Groomed: путь копии — последней строкой") {
        every { source.getTask(START_COMMAND_ISSUE) } returns makeGroomedStartCommandTask()
        `when` {
            command.parse(makeWorktreeStartArgs())
            then {
                verifySequence {
                    executor.perform(makeStartCommandCopyBranch())
                    console.line(START_COMMAND_CREATE_REPORT)
                    executor.perform(makeStartCommandMove())
                    console.line(START_COMMAND_MOVE_REPORT)
                    console.line(START_COMMAND_COPY)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы start: ${case.arg1}" },
        case(arg1 = makeNoStartArgs()),
        case(arg1 = makeWordIssueStartArgs()),
        case(arg1 = makeExtraStartArgs()),
        case(arg1 = makeTaskFromStartArgs()),
        case(arg1 = makeLongFromStartArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }

    // Slug не по правилам веток — сбой BranchName (код 2).
    shouldThrowExactlyTest<TaskError.Failure> {
        command.parse(makeBadSlugStartArgs())
    }
})
