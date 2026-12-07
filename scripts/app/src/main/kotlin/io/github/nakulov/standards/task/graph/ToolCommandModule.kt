package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey
import io.github.nakulov.standards.task.cli.Command
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.install.UpdateCommand
import io.github.nakulov.standards.task.shell.Shell

/** Прежние служебные команды — вехи, обновление — по имени в рабочем графе. */
@Module
object ToolCommandModule {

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
