package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.CliktError

/**
 * Корень разбора `task` для [TaskLauncher]: выполнить аргументы и дать справку по ошибке Clikt. Свой интерфейс, а не
 * класс Clikt: запуск проверяется моком корня, разбор — спекой [TaskCommand]. [getFormattedHelp] — с сигнатурой
 * `BaseCliktCommand.getFormattedHelp`: [TaskCommand] реализует её унаследованной функцией Clikt.
 */
interface RootCommand {

    fun execute(args: List<String>)

    fun getFormattedHelp(error: CliktError?): String?
}
