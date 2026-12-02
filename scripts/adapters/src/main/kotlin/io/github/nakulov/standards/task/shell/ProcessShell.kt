package io.github.nakulov.standards.task.shell

import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import java.io.IOException
import java.io.InputStream
import java.nio.file.Path
import java.util.concurrent.CompletableFuture

/**
 * Запуск команды процессом в [directory]. Нет программы — [TaskError.Failure] с подсказкой.
 */
class ProcessShell
@Inject constructor(
    @TaskDirectory
    private val directory: Path,
) : Shell {

    override fun run(command: List<String>): ShellResult {
        val program = command.first()
        val process = try {
            ProcessBuilder(command).directory(directory.toFile())
                .start()
        } catch (error: IOException) {
            throw TaskError.Failure(
                message = "не найдена команда $program — установите: brew install $program",
                cause = error,
            )
        }
        // stderr читается параллельно: большой вывод в один поток не заблокирует процесс.
        val err = CompletableFuture.supplyAsync { readText(process.errorStream) }
        val out = readText(process.inputStream)
        return ShellResult(code = process.waitFor(), out = out, err = err.get())
    }

    private fun readText(stream: InputStream): String {
        return stream.bufferedReader()
            .readText()
    }
}
