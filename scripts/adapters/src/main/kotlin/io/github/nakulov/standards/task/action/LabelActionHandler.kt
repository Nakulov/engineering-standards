package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import jakarta.inject.Inject
import java.net.URLEncoder

private const val LABELS = "$REPOSITORY/labels"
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

    // Имя метки — сегмент пути: «:» и пробел кодируются; URLEncoder пишет пробел «+», а GitHub в пути ждёт %20.
    private fun toPath(name: String): String {
        val encoded = URLEncoder.encode(name, Charsets.UTF_8)
            .replace(oldValue = "+", newValue = "%20")
        return "$LABELS/$encoded"
    }
}
