package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.task.graph.DaggerTaskComponent
import io.github.nakulov.standards.task.graph.LaunchModule
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path
import kotlin.system.exitProcess

private const val SETUP = "setup"
private const val DEBUG_ON = "1"

/**
 * Точка входа `task`. Шаблоны плагина — от папки установки ([findPluginRoot]); `setup` — подкоманда со своими кодами
 * выхода. Команды работают в текущей папке или в папке из `-C <папка>` ([WorkingDirectory]); объекты — из графа Dagger.
 */
fun main(args: Array<String>) {
    val launch = readLaunch()
    val invocation = try {
        WorkingDirectory(current = launch.directory.toFile()).split(args.toList())
    } catch (error: TaskError) {
        val message = error.message
            .orEmpty()
        SystemConsole(out = System.out, err = System.err).error(message)
        exitProcess(error.exitCode)
    }
    val workspace = DaggerTaskComponent.builder()
        .launchModule(LaunchModule(launch))
        .build()
        .createWorkspace(WorkspaceModule(invocation.directory.toPath()))
    // setup — подкоманда до таблицы команд: у неё свои коды выхода (--check — 1 при отклонениях), Task их не знает.
    if (invocation.args.firstOrNull() == SETUP) {
        val code = workspace.getSetup()
            .run(invocation.args.drop(n = 1))
        exitProcess(code)
    }
    val task = Task(
        commands = workspace.getCommands(),
        console = SystemConsole(out = System.out, err = System.err),
        debug = launch.debug,
    )
    exitProcess(task.run(invocation.args))
}

// Точка входа — единственное место, где программа читает окружение JVM: дальше она видит только Launch.
@Suppress("ForbiddenMethodCall")
private fun readLaunch(): Launch {
    val jar = Task::class.java
        .protectionDomain
        .codeSource
        .location
        .toURI()
    val jarPath = Path.of(jar)
    return Launch(
        directory = Path.of(System.getProperty(/* key = */ "user.dir")),
        debug = System.getenv(/* name = */ "TASK_DEBUG") == DEBUG_ON,
        home = Path.of(System.getProperty(/* key = */ "user.home")),
        path = System.getenv(/* name = */ "PATH")
            .orEmpty(),
        tempDirectory = Path.of(System.getProperty(/* key = */ "java.io.tmpdir")),
        pluginRoot = Path.of(findPluginRoot(jarPath.toString())),
    )
}
