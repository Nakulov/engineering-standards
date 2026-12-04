package io.github.nakulov.standards.task.graph

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.action.AdapterActionExecutor
import io.github.nakulov.standards.task.fact.AdapterFactSource
import io.github.nakulov.standards.task.setup.SetupRunner
import io.kotest.core.spec.style.BehaviorSpec

class WorkspaceComponentSpec : BehaviorSpec({
    val directory = makePluginDirectory()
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

    withGivens(
        nameFn = { case -> "справка прежней команды: ${case.arg1}" },
        case(arg1 = COMMIT_COMMAND),
        case(arg1 = DONE_COMMAND),
        case(arg1 = FINAL_COMMAND),
        case(arg1 = GROOMED_COMMAND),
        case(arg1 = NEW_COMMAND),
        case(arg1 = PLAN_COMMAND),
        case(arg1 = PR_COMMAND),
        case(arg1 = STAGE_COMMAND),
        case(arg1 = START_COMMAND),
        case(arg1 = UPDATE_COMMAND),
    ) { name ->
        shouldReturnTest(expected = LEGACY_USAGES.getValue(name)) {
            workspace.getCommands()
                .getValue(name)
                .usage
        }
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
