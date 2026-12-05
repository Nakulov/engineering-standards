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
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class PlanCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    // Плана нет — решение отказывает: проверяется разбор, а не решение.
    val source = mockk<FactSource> {
        every { getTask(PLAN_COMMAND_ISSUE) } returns makePlanCommandTask()
        every { getIssueBody(PLAN_COMMAND_ISSUE) } returns PLAN_COMMAND_BODY
        every { getBranch(PLAN_COMMAND_BRANCH) } returns makePlanCommandBranch()
        every { getBranch(PLAN_COMMAND_SHORT_BRANCH) } returns makePlanCommandShortBranch()
        every { findFileText(PLAN_COMMAND_PLAN) } returns null
        every { findFileText(PLAN_COMMAND_PARTS) } returns PLAN_COMMAND_PARTS_TEXT
    }
    val executor = mockk<ActionExecutor>()
    val console = mockk<Console> {
        justRun { error(PLAN_COMMAND_NO_PLAN_TEXT) }
    }
    val workspace = mockk<WorkspaceComponent> {
        every { getFactSource() } returns source
        every { getActionExecutor() } returns executor
    }
    val component = mockk<TaskComponent> {
        every { createWorkspace(any()) } returns workspace
    }
    val command = PlanCommand(component, console)
    command.context { obj = directory }

    // Путь частей — абсолютный и от папки -C: в факты идёт один и тот же /work/parts.md.
    withGivens(
        nameFn = { case -> "план ветки ${case.arg2}, плана в папке нет: ${case.arg1}" },
        case(arg1 = makePlanArgs(), arg2 = PLAN_COMMAND_BRANCH),
        case(arg1 = makeRelativePlanArgs(), arg2 = PLAN_COMMAND_BRANCH),
        case(arg1 = makeShortPlanArgs(), arg2 = PLAN_COMMAND_SHORT_BRANCH),
    ) { args, branch ->
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(args)
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.getTask(PLAN_COMMAND_ISSUE)
                    source.getIssueBody(PLAN_COMMAND_ISSUE)
                    source.getBranch(branch)
                    source.findFileText(PLAN_COMMAND_PLAN)
                    source.findFileText(PLAN_COMMAND_PARTS)
                    workspace.getActionExecutor()
                    console.error(PLAN_COMMAND_NO_PLAN_TEXT)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы plan: ${case.arg1}" },
        case(arg1 = makeNoPlanArgs()),
        case(arg1 = makeWordIssuePlanArgs()),
        case(arg1 = makeNoPartsPlanArgs()),
        case(arg1 = makeExtraPlanArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }

    // Slug не по правилам веток — сбой BranchName (код 2).
    shouldThrowExactlyTest<TaskError.Failure> {
        command.parse(makeBadSlugPlanArgs())
    }
})
