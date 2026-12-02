package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.Command
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.command.CommitCommand
import io.github.nakulov.standards.task.command.NewCommand
import io.github.nakulov.standards.task.command.StageCommand
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.install.UpdateCommand
import io.github.nakulov.standards.task.shell.Shell
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path

private const val STAGE_TEMPLATE = "templates/github/stage.md"

/** Прежние служебные команды — задачи, вехи, коммиты, обновление — по имени в рабочем графе. */
@Module
object ToolCommandModule {

    @Provides
    @IntoMap
    @StringKey("new")
    fun provideNew(
        git: Git,
        issues: Issues,
        board: Board,
    ): Command {
        return NewCommand(
            git = git,
            issues = issues,
            board = board,
        )
    }

    @Provides
    @IntoMap
    @StringKey("commit")
    fun provideCommit(git: Git, @TaskDirectory directory: Path): Command {
        return CommitCommand(git, directory.toFile())
    }

    @Provides
    @IntoMap
    @StringKey("stage")
    fun provideStage(gitHub: GitHub, launch: Launch): Command {
        val template = launch.pluginRoot
            .resolve(STAGE_TEMPLATE)
            .toFile()
        return StageCommand(gitHub, template)
    }

    @Provides
    @IntoMap
    @StringKey("update")
    fun provideUpdate(
        shell: Shell,
        launch: Launch,
        download: Download,
    ): Command {
        return UpdateCommand(
            installation = TaskInstallation(launch.home.resolve(TaskInstallation.DIRECTORY)),
            token = GitHubToken(launch.home, shell),
            download = download,
        )
    }
}
