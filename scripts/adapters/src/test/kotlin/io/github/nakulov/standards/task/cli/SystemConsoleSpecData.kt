package io.github.nakulov.standards.task.cli

import java.io.ByteArrayOutputStream
import java.io.PrintStream

const val CONSOLE_LINE = "PR создан"
const val CONSOLE_LINE_OUTPUT = "PR создан\n"
const val CONSOLE_ERROR = "задача не Groomed"
const val CONSOLE_ERROR_OUTPUT = "задача не Groomed\n"

fun makePrintStream(stream: ByteArrayOutputStream): PrintStream {
    return PrintStream(
        stream,
        /* autoFlush = */ true,
        Charsets.UTF_8,
    )
}
