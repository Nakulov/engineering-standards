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

class FinalCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    // Правки в папке — решение отказывает после сбора фактов: по чтениям видно, какой запрос собран.
    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeDirtyFinalCommandWorkspace()
        every { findLongBranch(FINAL_COMMAND_ISSUE) } returns makeFinalCommandLong()
        every { getBranch(FINAL_COMMAND_BRANCH) } returns makeFinalCommandBranch()
        every { findPullRequest(FINAL_COMMAND_BRANCH) } returns null
        every { getTask(FINAL_COMMAND_ISSUE) } returns makeFinalCommandTask()
        every { getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE) } returns emptyList()
        every { findFileText(FINAL_COMMAND_BODY_PATH) } returns FINAL_COMMAND_TEXT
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
    val command = FinalCommand(component, console)
    command.context { obj = directory }

    // Путь файла PR — абсолютный и от папки -C: в факты идёт один и тот же /work/final.md.
    withGivens(
        nameFn = { case -> "правки в папке: ${case.arg1}" },
        case(arg1 = makeFinalCommandArgs()),
        case(arg1 = makeRelativeFinalCommandArgs()),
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
                    source.findLongBranch(FINAL_COMMAND_ISSUE)
                    source.getBranch(FINAL_COMMAND_BRANCH)
                    source.findPullRequest(FINAL_COMMAND_BRANCH)
                    source.getTask(FINAL_COMMAND_ISSUE)
                    source.getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE)
                    source.findFileText(FINAL_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    console.error(FINAL_COMMAND_DIRTY_TEXT)
                }
            }
        }
    }

    given(name = "чистая папка: ветка, проверка, отправка, PR не черновик, In review") {
        every { source.getWorkspace() } returns makeCleanFinalCommandWorkspace()
        every { executor.perform(makeFinalCommandCreate()) } returns null
        every { executor.perform(makeFinalCommandCheck()) } returns null
        every { executor.perform(makeFinalCommandPush()) } returns null
        every { executor.perform(makeFinalCommandPullRequest()) } returns FINAL_COMMAND_URL
        every { executor.perform(makeFinalCommandMove()) } returns null
        `when` {
            command.parse(makeFinalCommandArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getWorkspace()
                    source.findLongBranch(FINAL_COMMAND_ISSUE)
                    source.getBranch(FINAL_COMMAND_BRANCH)
                    source.findPullRequest(FINAL_COMMAND_BRANCH)
                    source.getTask(FINAL_COMMAND_ISSUE)
                    source.getBranchAddedPaths(FINAL_COMMAND_LONG_REF, FINAL_COMMAND_ADDED_BASE)
                    source.findFileText(FINAL_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    executor.perform(makeFinalCommandCreate())
                    console.line(FINAL_COMMAND_CREATE_REPORT)
                    executor.perform(makeFinalCommandCheck())
                    console.line(FINAL_COMMAND_CHECK_REPORT)
                    executor.perform(makeFinalCommandPush())
                    console.line(FINAL_COMMAND_PUSH_REPORT)
                    executor.perform(makeFinalCommandPullRequest())
                    console.line(FINAL_COMMAND_PR_REPORT)
                    console.line(FINAL_COMMAND_URL)
                    executor.perform(makeFinalCommandMove())
                    console.line(FINAL_COMMAND_MOVE_REPORT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы final: ${case.arg1}" },
        case(arg1 = makeNoFinalCommandArgs()),
        case(arg1 = makeNoTitleFinalCommandArgs()),
        case(arg1 = makeNoBodyFinalCommandArgs()),
        case(arg1 = makeBlankTitleFinalCommandArgs()),
        case(arg1 = makeWordIssueFinalCommandArgs()),
        case(arg1 = makeExtraFinalCommandArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
