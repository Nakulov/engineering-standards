package io.github.nakulov.standards.task.graph

import io.github.nakulov.kotestkit.shouldReturnTest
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
})
