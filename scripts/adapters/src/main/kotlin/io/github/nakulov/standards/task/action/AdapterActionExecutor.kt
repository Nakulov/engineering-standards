package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject

/**
 * Исполнитель действий решения: маршрутизатор по обработчикам областей. Сбой останавливает выполнение на первом
 * действии: ошибка адаптера идёт дальше без обёртки, отката нет — повтор команды заново читает факты. Новая область —
 * свой sealed-интерфейс в `:core`, свой обработчик и ветка здесь.
 */
class AdapterActionExecutor
@Inject constructor(
    private val gitHub: GitHubActionHandler,
    private val console: Console,
) : ActionExecutor {

    override fun execute(actions: List<Action>, isDryRun: Boolean) {
        for (action in actions) {
            if (isDryRun) {
                console.line(action.describe())
            } else {
                perform(action)
                console.line(action.report())
            }
        }
    }

    // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
    private fun perform(action: Action) {
        if (action is GitHubAction) {
            gitHub.perform(action)
        } else {
            throw TaskError.Failure(
                message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                    "AdapterActionExecutor",
            )
        }
    }
}
