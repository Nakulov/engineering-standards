package io.github.nakulov.standards.task.graph

import io.github.nakulov.kotestkit.TestOptions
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

    shouldReturnTest(expected = makeLegacyCommandNames()) {
        workspace.getCommands()
            .keys
    }

    // Справка обёрток корня (LEGACY_USAGES) — копия Command.usage без рабочего графа: имена и строки сверяются с
    // командами графа.
    shouldReturnTest(
        expected = LEGACY_USAGES.keys,
        options = TestOptions(name = "справка обёрток — для тех же команд, что в графе"),
    ) {
        workspace.getCommands()
            .keys
    }

    shouldReturnTest(
        expected = LEGACY_USAGES.getValue(UPDATE_COMMAND),
        options = TestOptions(name = "справка прежней команды: update"),
    ) {
        workspace.getCommands()
            .getValue(UPDATE_COMMAND)
            .usage
    }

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
