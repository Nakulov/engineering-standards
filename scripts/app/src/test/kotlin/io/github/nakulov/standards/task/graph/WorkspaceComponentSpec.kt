package io.github.nakulov.standards.task.graph

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.task.action.AdapterActionExecutor
import io.github.nakulov.standards.task.fact.AdapterFactSource
import io.github.nakulov.standards.task.setup.SetupRunner
import io.kotest.core.spec.style.BehaviorSpec

class WorkspaceComponentSpec : BehaviorSpec({
    val directory = makeWorkDirectory()
    val workspace = DaggerTaskComponent.builder()
        .launchModule(LaunchModule(makeLaunch(directory)))
        .build()
        .createWorkspace(WorkspaceModule(directory))

    shouldReturnTest(expected = AdapterFactSource::class) {
        workspace.getFactSource()::class
    }

    shouldReturnTest(expected = AdapterActionExecutor::class) {
        workspace.getActionExecutor()::class
    }

    shouldReturnTest(expected = SetupRunner::class) {
        workspace.getSetupRunner()::class
    }
})
