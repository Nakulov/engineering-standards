package io.github.nakulov.standards.task.graph

import com.github.ajalt.clikt.core.CoreCliktCommand
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import io.github.nakulov.standards.task.cli.CommitCommand
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.DoneCommand
import io.github.nakulov.standards.task.cli.FinalCommand
import io.github.nakulov.standards.task.cli.GroomedCommand
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.NewCommand
import io.github.nakulov.standards.task.cli.PlanCommand
import io.github.nakulov.standards.task.cli.PrCommand
import io.github.nakulov.standards.task.cli.SetupCommand
import io.github.nakulov.standards.task.cli.StartCommand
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
    @IntoSet
    fun provideSetup(component: TaskComponent): CoreCliktCommand {
        return SetupCommand(component)
    }

    @Provides
    @IntoSet
    fun provideCommit(component: TaskComponent, console: Console): CoreCliktCommand {
        return CommitCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideDone(component: TaskComponent, console: Console): CoreCliktCommand {
        return DoneCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideFinal(component: TaskComponent, console: Console): CoreCliktCommand {
        return FinalCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideGroomed(component: TaskComponent, console: Console): CoreCliktCommand {
        return GroomedCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideNew(component: TaskComponent, console: Console): CoreCliktCommand {
        return NewCommand(component, console)
    }

    @Provides
    @IntoSet
    fun providePlan(component: TaskComponent, console: Console): CoreCliktCommand {
        return PlanCommand(component, console)
    }

    @Provides
    @IntoSet
    fun providePr(component: TaskComponent, console: Console): CoreCliktCommand {
        return PrCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideStart(component: TaskComponent, console: Console): CoreCliktCommand {
        return StartCommand(component, console)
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
