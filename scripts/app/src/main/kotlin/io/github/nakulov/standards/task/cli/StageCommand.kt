package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.subcommands
import io.github.nakulov.standards.task.graph.TaskComponent

private const val STAGE_HELP = "create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону"

/** `stage`: у этапа одна подкоманда — [StageCreateCommand]; весь разбор и вызов ядра — в ней. */
class StageCommand(
    component: TaskComponent,
    console: Console,
    launch: Launch,
) : CoreCliktCommand(name = "stage") {

    init {
        subcommands(
            StageCreateCommand(
                component,
                console,
                launch,
            ),
        )
    }

    override fun help(context: Context): String {
        return STAGE_HELP
    }

    override fun run() {
        // Корень только отдаёт управление подкоманде: папка -C уже в контексте.
    }
}
