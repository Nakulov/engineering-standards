package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.SystemConsole
import java.nio.file.FileSystem

/**
 * Окружение запуска в общем графе. [launch] — экземпляром модуля, а не `@BindsInstance`: тот требует вложенный
 * `@Component.Factory` (KT-CLASS-9).
 */
@Module
class LaunchModule(
    private val launch: Launch,
) {

    @Provides
    fun provideLaunch(): Launch {
        return launch
    }

    @Provides
    fun provideFileSystem(): FileSystem {
        return launch.directory
            .fileSystem
    }

    @Provides
    fun provideConsole(): Console {
        return SystemConsole(out = System.out, err = System.err)
    }
}
