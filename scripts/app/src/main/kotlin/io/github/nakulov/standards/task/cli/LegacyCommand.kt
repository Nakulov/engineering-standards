package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

/**
 * Прежняя команда `task` под корнем Clikt, пока её не перевела подзадача эпика #107: аргументы — как есть, команда —
 * из рабочего графа папки `-C`. Справка [usage] — без рабочего графа.
 */
class LegacyCommand(
    name: String,
    private val usage: String,
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name) {

    override val treatUnknownOptionsAsArgs: Boolean = true

    private val directory: Path by requireObject()
    private val args: List<String> by argument(name = "<аргументы>").multiple()

    override fun help(context: Context): String {
        return usage
    }

    override fun run() {
        component.createWorkspace(WorkspaceModule(directory)).getCommands()
            .getValue(commandName)
            .run(args, console)
    }
}
