package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label

private const val AREA = "метки"
private const val FOREIGN_HINT = "тип задачи только type:*, перенос старой метки — вручную: " +
    "gh label edit <старая> --name type:…"

/**
 * Метки типа задачи — на них держатся `task new` и `task start`: [standard] — эталон из `labels.yml`, [actual] —
 * метки репозитория, [usedDefaults] — стандартные метки GitHub из [actual], которые стоят на задачах.
 */
data class LabelFacts(
    val standard: List<Label>,
    val actual: List<Label>,
    val usedDefaults: Set<String>,
) {

    companion object {

        /** Метки, которые GitHub создаёт в каждом новом репозитории: сборщик спрашивает, стоят ли они на задачах. */
        val GITHUB_DEFAULTS: Set<String> = setOf(
            "bug",
            "documentation",
            "duplicate",
            "enhancement",
            "good first issue",
            "help wanted",
            "invalid",
            "question",
            "wontfix",
            "accessibility",
        )
    }
}

/**
 * Метки типа: нет — создать, цвет (без учёта регистра) или описание отличаются — перезаписать. Стандартные метки
 * GitHub удаляются; стоят на задачах — удаляющим действием. Прочие метки не угадываются и не переносятся — одна
 * заметка: какая метка проекта значит эпик, по имени не узнать.
 */
fun LabelFacts.decideLabels(): StepResult {
    val actualByName = actual.associateBy { label -> label.name }
    val syncActions = standard.mapNotNull { label ->
        decideLabel(standard = label, actual = actualByName[label.name])
    }
    val deleteActions = actual.filter { label -> label.name in LabelFacts.GITHUB_DEFAULTS }
        .map { label -> LabelAction.DeleteLabel(name = label.name, isDestructive = label.name in usedDefaults) }
    return StepResult(
        area = AREA,
        actions = syncActions + deleteActions,
        messages = listOfNotNull(decideForeign()),
    )
}

private fun decideLabel(standard: Label, actual: Label?): LabelAction? {
    if (actual == null) return LabelAction.CreateLabel(label = standard)
    val isSame = actual.color
        .equals(standard.color, ignoreCase = true) && actual.description == standard.description
    return if (isSame) {
        null
    } else {
        LabelAction.UpdateLabel(label = standard)
    }
}

private fun LabelFacts.decideForeign(): StepMessage? {
    val known = standard.map { label -> label.name }
        .toSet() + LabelFacts.GITHUB_DEFAULTS
    val foreign = actual.map { label -> label.name }
        .filter { name -> name !in known }
        .sorted()
    if (foreign.isEmpty()) return null
    return StepMessage(
        kind = MessageKind.NOTE,
        text = "вне стандарта: ${foreign.joinToString(separator = ", ")} — $FOREIGN_HINT",
    )
}
