package io.github.nakulov.standards.repochecks

import io.github.nakulov.standards.setup.LabelFacts
import io.github.nakulov.standards.task.newtask.IssueTemplate

private const val LABELS = "labels.yml"

/**
 * Шаблоны `templates/github/ISSUE_TEMPLATE/`, чьей метки типа нет в `templates/github/labels.yml`.
 * Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
 */
fun findTemplatesWithoutLabel(): List<String> {
    val github = RepoRoot.path
        .resolve(/* other = */ "templates/github")
        .toFile()
    val labelsText = github.resolve(relative = LABELS)
        .readText()
    val labels = LabelFacts.parseLabels(text = labelsText, file = LABELS)
    val names = labels.map { label -> label.name }
    val templates = github.resolve(relative = "ISSUE_TEMPLATE")
        .listFiles { file -> file.extension == "md" }
        .orEmpty()
        .sortedBy { file -> file.name }
    return templates.filter { file -> IssueTemplate.findTypeLabel(file.readText()) !in names }
        .map { file -> file.name }
}
