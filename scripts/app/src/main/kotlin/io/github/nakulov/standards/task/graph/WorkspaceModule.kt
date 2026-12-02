package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.task.shell.TaskDirectory
import java.nio.file.Path

/** Папка `-C` (или текущая) в рабочем графе. */
@Module
class WorkspaceModule(
    val directory: Path,
) {

    @Provides
    @TaskDirectory
    fun provideDirectory(): Path {
        return directory
    }
}
