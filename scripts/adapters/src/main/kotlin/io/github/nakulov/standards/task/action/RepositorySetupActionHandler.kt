package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import jakarta.inject.Inject

private const val BOOLEAN_FIELD = "-F"
private const val STRING_FIELD = "-f"

/** Выполнение действий шагов `setup` над репозиторием GitHub. Новый тип [RepositorySetupAction] — ветка здесь. */
class RepositorySetupActionHandler
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun perform(action: RepositorySetupAction) {
        when (action) {
            is RepositorySetupAction.UpdateRepositorySettings -> updateSettings(action)
        }
    }

    private fun updateSettings(action: RepositorySetupAction.UpdateRepositorySettings) {
        val fields = action.changes
            .flatMap { change -> listOf(toFieldFlag(change.to), "${change.name}=${change.to}") }
        val patch = listOf(
            API,
            "--method",
            "PATCH",
            REPOSITORY,
        )
        gitHub.write(patch + fields)
    }

    // -F передаёт true/false JSON-булевым, -f — строкой: булево поле GitHub строку "true" не принимает.
    private fun toFieldFlag(value: String): String {
        return if (value == "true" || value == "false") BOOLEAN_FIELD else STRING_FIELD
    }
}
