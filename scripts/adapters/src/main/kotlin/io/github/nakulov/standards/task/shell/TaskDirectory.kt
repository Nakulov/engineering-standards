package io.github.nakulov.standards.task.shell

import jakarta.inject.Qualifier

/**
 * Папка, в которой работает `task`: текущая или из `-C <папка>`. В графе несколько `Path` (`Launch.directory`,
 * `Launch.home`) — квалификатор выбирает папку команды.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class TaskDirectory
