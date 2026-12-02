package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.Command
import io.github.nakulov.standards.task.command.CheckRunner
import io.github.nakulov.standards.task.command.DoneCommand
import io.github.nakulov.standards.task.command.FinalCommand
import io.github.nakulov.standards.task.command.GroomedCommand
import io.github.nakulov.standards.task.command.PlanArchive
import io.github.nakulov.standards.task.command.PlanCommand
import io.github.nakulov.standards.task.command.PrCommand
import io.github.nakulov.standards.task.command.Publisher
import io.github.nakulov.standards.task.command.StartCommand
import io.github.nakulov.standards.task.command.WorktreeFiles
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.github.nakulov.standards.task.shell.Shell
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path

/** Прежние команды цикла задачи — от groomed до final — по имени в рабочем графе. */
@Module
object FlowCommandModule {

    @Provides
    @IntoMap
    @StringKey("groomed")
    fun provideGroomed(issues: Issues, board: Board): Command {
        return GroomedCommand(issues, board)
    }

    @Provides
    @IntoMap
    @StringKey("plan")
    fun providePlan(
        git: Git,
        issues: Issues,
        board: Board,
        @TaskDirectory directory: Path,
    ): Command {
        return PlanCommand(
            git = git,
            issues = issues,
            board = board,
            directory = directory.toFile(),
        )
    }

    @Provides
    @IntoMap
    @StringKey("start")
    fun provideStart(
        git: Git,
        issues: Issues,
        board: Board,
    ): Command {
        return StartCommand(
            git = git,
            issues = issues,
            board = board,
            files = WorktreeFiles(git),
        )
    }

    @Provides
    @IntoMap
    @StringKey("pr")
    fun providePr(
        git: Git,
        issues: Issues,
        board: Board,
        pullRequests: PullRequests,
        publisher: Publisher,
    ): Command {
        return PrCommand(
            git = git,
            issues = issues,
            board = board,
            pullRequests = pullRequests,
            publisher = publisher,
        )
    }

    @Provides
    @IntoMap
    @StringKey("done")
    fun provideDone(
        git: Git,
        issues: Issues,
        board: Board,
    ): Command {
        return DoneCommand(
            git = git,
            issues = issues,
            board = board,
        )
    }

    @Provides
    @IntoMap
    @StringKey("final")
    fun provideFinal(
        git: Git,
        issues: Issues,
        board: Board,
        publisher: Publisher,
    ): Command {
        return FinalCommand(
            git = git,
            issues = issues,
            board = board,
            publisher = publisher,
        )
    }

    @Provides
    fun providePublisher(
        shell: Shell,
        git: Git,
        issues: Issues,
        pullRequests: PullRequests,
    ): Publisher {
        return Publisher(
            git = git,
            issues = issues,
            pullRequests = pullRequests,
            checks = CheckRunner(shell),
            archive = PlanArchive(git),
        )
    }
}
