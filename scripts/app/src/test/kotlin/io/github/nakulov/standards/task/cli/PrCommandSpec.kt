package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.ProgramResult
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
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class PrCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    // Правки в папке — решение отказывает после сбора фактов: по чтениям видно, какой запрос собран.
    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeDirtyPrCommandWorkspace()
        every { findPullRequest(PR_COMMAND_BRANCH) } returns null
        every { getBranch(PR_COMMAND_BRANCH) } returns makePrCommandBranch()
        every { getAddedPaths(PR_COMMAND_ADDED_BASE) } returns emptyList()
        every { findFileText(PR_COMMAND_BODY_PATH) } returns PR_COMMAND_TEXT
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
    val command = PrCommand(component, console)
    command.context { obj = directory }

    // Путь файла PR — абсолютный и от папки -C: в факты идёт один и тот же /work/pr.md.
    withGivens(
        nameFn = { case -> "публикация в dev, правки в папке: ${case.arg1}" },
        case(arg1 = makePrCommandArgs()),
        case(arg1 = makeRelativePrCommandArgs()),
    ) { args ->
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(args)
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(PR_COMMAND_BRANCH)
                    source.getBranch(PR_COMMAND_BRANCH)
                    source.getAddedPaths(PR_COMMAND_ADDED_BASE)
                    source.findFileText(PR_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    console.error(PR_COMMAND_DIRTY_TEXT)
                }
            }
        }
    }

    given(name = "--part: планы ветки не читаются") {
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makePartPrCommandArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(PR_COMMAND_BRANCH)
                    source.getBranch(PR_COMMAND_BRANCH)
                    source.findFileText(PR_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    console.error(PR_COMMAND_DIRTY_TEXT)
                }
            }
        }
    }

    given(name = "чистая папка: проверка, отправка, черновик и ссылка на него") {
        every { source.getWorkspace() } returns makeCleanPrCommandWorkspace()
        every { executor.perform(makePrCommandCheck()) } returns null
        every { executor.perform(makePrCommandPush()) } returns null
        every { executor.perform(makePrCommandCreate()) } returns PR_COMMAND_URL
        `when` {
            command.parse(makePrCommandArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(PR_COMMAND_BRANCH)
                    source.getBranch(PR_COMMAND_BRANCH)
                    source.getAddedPaths(PR_COMMAND_ADDED_BASE)
                    source.findFileText(PR_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    executor.perform(makePrCommandCheck())
                    console.line(PR_COMMAND_CHECK_REPORT)
                    executor.perform(makePrCommandPush())
                    console.line(PR_COMMAND_PUSH_REPORT)
                    executor.perform(makePrCommandCreate())
                    console.line(PR_COMMAND_CREATE_REPORT)
                    console.line(PR_COMMAND_URL)
                }
            }
        }
    }

    given(name = "--ready без PR: задача не читается, правки не мешают") {
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeReadyPrCommandArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(PR_COMMAND_BRANCH)
                    workspace.getActionExecutor()
                    console.error(PR_COMMAND_NO_PULL_REQUEST_TEXT)
                }
            }
        }
    }

    given(name = "--ready, PR открыт: задача читается, PR в ревью, карточка в In review") {
        every { source.findPullRequest(PR_COMMAND_BRANCH) } returns makeOpenPrCommandPullRequest()
        every { source.getTask(PR_COMMAND_ISSUE) } returns makePrCommandTask()
        every { executor.perform(makePrCommandReady()) } returns null
        every { executor.perform(makePrCommandMove()) } returns null
        `when` {
            command.parse(makeReadyPrCommandArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findPullRequest(PR_COMMAND_BRANCH)
                    source.getTask(PR_COMMAND_ISSUE)
                    workspace.getActionExecutor()
                    executor.perform(makePrCommandReady())
                    console.line(PR_COMMAND_READY_REPORT)
                    executor.perform(makePrCommandMove())
                    console.line(PR_COMMAND_MOVE_REPORT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы pr: ${case.arg1}" },
        case(arg1 = makeNoPrCommandArgs()),
        case(arg1 = makeNoBodyPrCommandArgs()),
        case(arg1 = makeBlankTitlePrCommandArgs()),
        case(arg1 = makeReadyWithPartPrCommandArgs()),
        case(arg1 = makeReadyWithTitlePrCommandArgs()),
        case(arg1 = makeExtraPrCommandArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
