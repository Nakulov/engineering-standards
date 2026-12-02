package io.github.nakulov.standards.task.graph

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.task.cli.TaskLauncher
import io.kotest.core.spec.style.BehaviorSpec

class TaskComponentSpec : BehaviorSpec({
    val component = DaggerTaskComponent.builder()
        .launchModule(LaunchModule(makeLaunch(makeWorkDirectory())))
        .build()

    shouldReturnTest(expected = TASK_HELP) {
        component.getTaskCommand()
            .getFormattedHelp()
    }

    shouldReturnTest(expected = TaskLauncher::class) {
        component.getLauncher()::class
    }
})
