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
import io.github.nakulov.standards.task.graph.makeLaunch
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class StageCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeCommandDirectory()
    val source = mockk<FactSource> {
        every { findFileText(STAGE_COMMAND_TEMPLATE_PATH) } returns STAGE_COMMAND_TEMPLATE
        every { findFileText(STAGE_COMMAND_BODY_PATH) } returns STAGE_COMMAND_FILLED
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
    // pluginRoot = папка -C: путь шаблона в факты идёт /work/templates/github/stage.md.
    val command = StageCommand(
        component,
        console,
        makeLaunch(directory),
    )
    command.context { obj = directory }

    given(name = "описание заполнено: веха создана, ссылка напечатана") {
        every { executor.perform(makeStageCommandAction()) } returns STAGE_COMMAND_URL
        `when` {
            command.parse(makeStageCreateArgs())
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.findFileText(STAGE_COMMAND_TEMPLATE_PATH)
                    source.findFileText(STAGE_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    executor.perform(makeStageCommandAction())
                    console.line(STAGE_COMMAND_REPORT)
                    console.line(STAGE_COMMAND_URL)
                }
            }
        }
    }

    given(name = "пустой раздел: отказ, код 1") {
        every { source.findFileText(STAGE_COMMAND_BODY_PATH) } returns STAGE_COMMAND_EMPTY
        `when` {
            shouldThrow<ProgramResult> {
                command.parse(makeStageCreateArgs())
            }
            then {
                verifySequence {
                    component.createWorkspace(any())
                    workspace.getFactSource()
                    source.findFileText(STAGE_COMMAND_TEMPLATE_PATH)
                    source.findFileText(STAGE_COMMAND_BODY_PATH)
                    workspace.getActionExecutor()
                    console.error(STAGE_COMMAND_REFUSAL)
                }
            }
        }
    }

    // Наследники UsageError: TaskLauncher переводит их в одну строку stderr и код 2.
    withGivens(
        nameFn = { case -> "аргументы stage: ${case.arg1}" },
        case(arg1 = makeNoSubcommandStageArgs()),
        case(arg1 = makeUnknownSubcommandStageArgs()),
        case(arg1 = makeNoTitleStageArgs()),
        case(arg1 = makeNoBodyStageArgs()),
        case(arg1 = makeBadDueStageArgs()),
        case(arg1 = makeExtraStageArgs()),
    ) { args ->
        shouldThrowTest<UsageError> {
            command.parse(args)
        }
    }
})
