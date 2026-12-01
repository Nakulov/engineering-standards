package io.github.nakulov.standards.task.cli

import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class PluginRootSpec : BehaviorSpec({
    shouldReturnTest(expected = "/Users/u/.local/share/engineering-standards/task") {
        findPluginRoot(jar = "/Users/u/.local/share/engineering-standards/task/lib/scripts-1.0.3.jar")
    }
})
