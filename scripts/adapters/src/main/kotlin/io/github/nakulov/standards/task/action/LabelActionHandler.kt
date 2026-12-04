package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.LABELS
import io.github.nakulov.standards.task.github.GitHub.Companion.encodeUrlPart
import jakarta.inject.Inject

private const val METHOD = "--method"
private const val FIELD = "-f"

/** Выполнение действий над метками репозитория. Новый тип [LabelAction] — ветка здесь. */
class LabelActionHandler
@Inject constructor(
    private val gitHub: GitHub,
) {

    fun perform(action: LabelAction) {
        when (action) {
            is LabelAction.CreateLabel -> createLabel(action.label)
            is LabelAction.UpdateLabel -> updateLabel(action.label)
            is LabelAction.DeleteLabel -> deleteLabel(action.name)
        }
    }

    private fun createLabel(label: Label) {
        val post = listOf(
            API,
            METHOD,
            "POST",
            LABELS,
            FIELD,
            "name=${label.name}",
        )
        gitHub.write(post + toFields(label))
    }

    private fun updateLabel(label: Label) {
        val patch = listOf(
            API,
            METHOD,
            "PATCH",
            toPath(label.name),
        )
        gitHub.write(patch + toFields(label))
    }

    private fun deleteLabel(name: String) {
        val delete = listOf(
            API,
            METHOD,
            "DELETE",
            toPath(name),
        )
        gitHub.write(delete)
    }

    private fun toFields(label: Label): List<String> {
        return listOf(
            FIELD,
            "color=${label.color}",
            FIELD,
            "description=${label.description}",
        )
    }

    private fun toPath(name: String): String {
        return "$LABELS/${encodeUrlPart(name)}"
    }
}
