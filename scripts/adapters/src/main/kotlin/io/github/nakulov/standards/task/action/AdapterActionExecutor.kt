package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.action.ReleaseAction
import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject

/**
 * Исполнитель действий решения: маршрутизатор по обработчикам областей. Ошибка обработчика идёт дальше без обёртки.
 * Новая область — свой sealed-интерфейс в `:core`, свой обработчик и ветка здесь.
 */
class AdapterActionExecutor
@Inject constructor(
    private val gitHub: GitHubActionHandler,
    private val git: GitActionHandler,
    private val branch: BranchActionHandler,
    private val file: FileActionHandler,
    private val check: CheckActionHandler,
    private val release: ReleaseActionHandler,
) : ActionExecutor {

    // Action — не sealed (области в своих файлах, KT-NAME-3): тип без обработчика ловится здесь, а не компилятором.
    override fun perform(action: Action): String? {
        when (action) {
            is GitHubAction -> return gitHub.perform(action)

            is GitAction -> git.perform(action)

            is BranchAction -> branch.perform(action)

            is FileAction -> file.perform(action)

            is CheckAction -> check.perform(action)

            is ReleaseAction -> release.perform(action)

            else -> throw TaskError.Failure(
                message = "нет обработчика действия «${action.describe()}» — область без обработчика в " +
                    "AdapterActionExecutor",
            )
        }
        // У действий остальных областей итога нет.
        return null
    }
}
