package io.github.nakulov.standards.task.graph

import com.github.ajalt.clikt.core.CoreCliktCommand
import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskCommand
import io.github.nakulov.standards.task.cli.TaskLauncher

/** Корень `task` над набором подкоманд и его запуск. */
@Module
object CliModule {

    @Provides
    fun provideTaskCommand(launch: Launch, commands: Set<@JvmSuppressWildcards CoreCliktCommand>): TaskCommand {
        return TaskCommand(launch, commands)
    }

    @Provides
    fun provideLauncher(
        root: TaskCommand,
        console: Console,
        launch: Launch,
    ): TaskLauncher {
        return TaskLauncher(
            root,
            console,
            isDebug = launch.debug,
        )
    }
}
