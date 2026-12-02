package io.github.nakulov.standards.task.graph

import com.github.ajalt.clikt.core.CoreCliktCommand
import dagger.Module
import dagger.Provides
import dagger.multibindings.ElementsIntoSet
import dagger.multibindings.IntoSet
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.LegacyCommand
import io.github.nakulov.standards.task.cli.LegacySetupCommand

// Справка прежних команд без рабочего графа: Command.usage — свойство экземпляра. Подзадача перевода команды убирает
// её строку и добавляет свою Clikt-команду @IntoSet. Копию с Command.usage сверяет WorkspaceComponentSpec — отсюда
// internal.
internal val LEGACY_USAGES = mapOf(
    "commit" to "--message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»",
    "done" to "— после слияния PR: свежий dev, ветка удалена, статус Done",
    "final" to "<N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR task/<N>-final → dev из " +
        "long/<N>-…",
    "groomed" to "<N> — задача из Backlog в Groomed: груминг закончен",
    "new" to "<тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — задача по шаблону типа в " +
        "Backlog",
    "plan" to "<N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; задача из Backlog — " +
        "в Groomed",
    "pr" to "--title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR по шаблону; " +
        "--ready — к ревью",
    "stage" to "create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону",
    "start" to "<N> <slug> [--long | --from long/<M>-…] [--worktree] — ветка task/<N>-<slug> от origin/dev, статус " +
        "In progress; --worktree — в копии .worktrees/<slug>",
    "update" to "— поставить последнюю версию task из GitHub Packages",
)

/** Прежние команды и `setup` в наборе подкоманд корня — обёртками, пока их не перевели подзадачи эпика #107. */
@Module
object LegacyCliModule {

    @Provides
    @ElementsIntoSet
    fun provideLegacyCommands(component: TaskComponent, console: Console): Set<CoreCliktCommand> {
        return LEGACY_USAGES.map { (name, usage) ->
            LegacyCommand(
                name = name,
                usage = usage,
                component = component,
                console = console,
            )
        }
            .toSet()
    }

    @Provides
    @IntoSet
    fun provideSetup(component: TaskComponent): CoreCliktCommand {
        return LegacySetupCommand(component)
    }
}
