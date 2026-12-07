package io.github.nakulov.standards.task.graph

import com.github.ajalt.clikt.core.CoreCliktCommand
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoSet
import io.github.nakulov.standards.task.cli.CommitCommand
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.DoneCommand
import io.github.nakulov.standards.task.cli.FinalCommand
import io.github.nakulov.standards.task.cli.PrCommand
import io.github.nakulov.standards.task.cli.StartCommand

/** Подкоманды рабочего цикла задачи: от старта до слияния. */
@Module
object WorkflowCliModule {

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
    fun providePr(component: TaskComponent, console: Console): CoreCliktCommand {
        return PrCommand(component, console)
    }

    @Provides
    @IntoSet
    fun provideStart(component: TaskComponent, console: Console): CoreCliktCommand {
        return StartCommand(component, console)
    }
}
