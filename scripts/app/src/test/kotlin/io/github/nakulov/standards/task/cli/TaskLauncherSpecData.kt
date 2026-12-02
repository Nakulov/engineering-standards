package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.PrintHelpMessage
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.UsageError

const val PRINTED_HELP = "Usage: task start [<options>]"
const val USAGE_LINE = "Error: got unexpected extra argument (x)"
const val PROGRAM_RESULT_CODE = 1
const val REFUSAL_MESSAGE = "#164 не в Groomed — сначала task groomed 164"
const val COMMAND_FAILURE_MESSAGE = "gh не ответил — проверьте сеть"
const val FAILURE_MESSAGE = "сломалось"
const val FAILURE_LINE = "сбой скрипта: java.lang.IllegalStateException: сломалось — подробности: TASK_DEBUG=1"

// Текст стектрейса исключения без кадров стека (см. makeScriptFailure): «класс: сообщение» и перевод строки.
const val FAILURE_TRACE = "java.lang.IllegalStateException: сломалось\n"

// Справка Clikt с ошибкой разбора — «Usage: …», пустая строка, «Error: …»: в stderr идёт только последняя строка.
const val USAGE_HELP = """Usage: task start [<options>]

Error: got unexpected extra argument (x)"""

fun makeTaskArgs(): List<String> {
    return listOf("start", "x")
}

fun makeHelpMessage(): PrintHelpMessage {
    return PrintHelpMessage(context = null)
}

fun makeUsageError(): UsageError {
    return UsageError(message = "got unexpected extra argument (x)")
}

fun makeProgramResult(): ProgramResult {
    return ProgramResult(statusCode = PROGRAM_RESULT_CODE)
}

fun makeRefusal(): TaskError {
    return TaskError.Refusal(message = REFUSAL_MESSAGE)
}

fun makeCommandFailure(): TaskError {
    return TaskError.Failure(message = COMMAND_FAILURE_MESSAGE)
}

// Без кадров стека: текст стектрейса не зависит от места создания исключения и сверяется с FAILURE_TRACE.
fun makeScriptFailure(): IllegalStateException {
    val failure = IllegalStateException(FAILURE_MESSAGE)
    failure.stackTrace = emptyArray()
    return failure
}
