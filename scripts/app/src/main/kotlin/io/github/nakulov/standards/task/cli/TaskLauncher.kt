package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.PrintHelpMessage
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.UsageError

/**
 * Запуск `task`: разбор корнем [root], ошибки — в код выхода (0 — сделано, 1 — отказ, 2 — сбой). Ошибка разбора —
 * одна строка в stderr; стектрейс сбоя — только при [isDebug] (`TASK_DEBUG=1`).
 */
class TaskLauncher(
    private val root: RootCommand,
    private val console: Console,
    private val isDebug: Boolean,
) {

    fun run(args: List<String>): Int {
        return try {
            root.execute(args)
            0
        } catch (error: PrintHelpMessage) {
            console.line(root.getFormattedHelp(error).orEmpty())
            error.statusCode
        } catch (error: UsageError) {
            console.error(toLine(error))
            2
        } catch (error: ProgramResult) {
            error.statusCode
        } catch (error: TaskError) {
            report(message = error.message.orEmpty(), error = error)
            error.exitCode
        } catch (@Suppress("TooGenericExceptionCaught") error: RuntimeException) {
            // Граница CLI: любой сбой — в код 2 и одну строку, стектрейс только при TASK_DEBUG=1.
            report(message = "сбой скрипта: $error — подробности: TASK_DEBUG=1", error = error)
            2
        }
    }

    // Справка Clikt с ошибкой — «Usage: …», пустая строка, «Error: …»: в stderr — одна строка ошибки.
    private fun toLine(error: UsageError): String {
        return root.getFormattedHelp(error).orEmpty()
            .lines()
            .last()
    }

    private fun report(message: String, error: Exception) {
        console.error(message)
        if (isDebug) {
            console.error(error.stackTraceToString())
        }
    }
}
