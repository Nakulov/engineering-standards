package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

private const val PLUGIN_ROOT = "/Users/u/projects/engineering-standards"
private const val INSTALL_ROOT = "/Users/u/.local/share/engineering-standards/task"

class PluginRootSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "корень шаблонов, TASK_PLUGIN_ROOT: ${case.arg1}" },
        case(arg1 = PLUGIN_ROOT, arg2 = PLUGIN_ROOT),
        case(arg1 = null, arg2 = INSTALL_ROOT),
    ) { environment, expected ->
        shouldReturnTest(expected) {
            findPluginRoot(environment, jar = "$INSTALL_ROOT/lib/scripts-1.0.3.jar")
        }
    }
})
