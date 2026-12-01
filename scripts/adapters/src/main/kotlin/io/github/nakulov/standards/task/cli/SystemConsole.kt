package io.github.nakulov.standards.task.cli

import java.io.PrintStream

/**
 * Вывод в потоки терминала: строки — в [out], ошибки — в [err]; точка входа передаёт `System.out` и `System.err`.
 */
class SystemConsole(
    private val out: PrintStream,
    private val err: PrintStream,
) : Console {

    override fun line(text: String) {
        out.println(text)
    }

    override fun error(text: String) {
        err.println(text)
    }
}
