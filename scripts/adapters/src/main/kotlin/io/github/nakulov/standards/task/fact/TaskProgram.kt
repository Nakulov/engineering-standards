package io.github.nakulov.standards.task.fact

import jakarta.inject.Qualifier

/**
 * Установленная программа `task` — цель ссылки `~/.local/bin/task`. В графе несколько `Path`; путь собирает `:app`:
 * папку установки знает только он.
 */
@Qualifier
@Retention(AnnotationRetention.RUNTIME)
annotation class TaskProgram
