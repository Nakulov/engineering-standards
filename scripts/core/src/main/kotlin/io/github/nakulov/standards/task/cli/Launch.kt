package io.github.nakulov.standards.task.cli

import java.nio.file.Path

private const val SCRATCH = "engineering-standards"

/**
 * Окружение запуска `task`: точка входа читает его один раз, дальше программа видит только его, а не `System`.
 * [directory] — текущая папка, [path] — переменная `PATH`, [pluginRoot] — папка установки с шаблонами.
 */
data class Launch(
    val directory: Path,
    val debug: Boolean,
    val home: Path,
    val path: String,
    val tempDirectory: Path,
    val pluginRoot: Path,
) {

    /** Папка черновиков `setup` во временной папке: файлы запросов `gh`, которые нельзя передать аргументом. */
    fun getScratchDirectory(): Path {
        return tempDirectory.resolve(SCRATCH)
    }
}
