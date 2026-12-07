package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.task.graph.DaggerTaskComponent
import io.github.nakulov.standards.task.graph.LaunchModule
import java.nio.file.Path
import kotlin.system.exitProcess

private const val DEBUG_ON = "1"

/**
 * Точка входа `task`: окружение — [readLaunch], разбор, команды и коды выхода — [TaskLauncher] из графа Dagger.
 * Шаблоны плагина — от папки установки: jar программы лежит в её `lib/`, шаблоны — в её `templates/`.
 */
fun main(args: Array<String>) {
    val component = DaggerTaskComponent.builder()
        .launchModule(LaunchModule(readLaunch()))
        .build()
    exitProcess(component.getLauncher().run(args.toList()))
}

// Точка входа — единственное место, где программа читает окружение JVM: дальше она видит только Launch.
@Suppress("ForbiddenMethodCall")
private fun readLaunch(): Launch {
    val jar = TaskLauncher::class.java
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
        pluginRoot = jarPath.parent
            .parent,
    )
}
