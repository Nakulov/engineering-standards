package io.github.nakulov.standards.task.graph

import dagger.Binds
import dagger.Module
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.UrlDownload
import io.github.nakulov.standards.task.pause.Pause
import io.github.nakulov.standards.task.pause.ThreadPause
import io.github.nakulov.standards.task.shell.ProcessShell
import io.github.nakulov.standards.task.shell.Shell

/** Адаптеры к своим интерфейсам: команды и адаптеры зависят от интерфейса, граф выбирает реализацию. */
@Module
interface AdapterModule {

    @Binds
    fun bindShell(shell: ProcessShell): Shell

    @Binds
    fun bindPause(pause: ThreadPause): Pause

    @Binds
    fun bindDownload(download: UrlDownload): Download
}
