package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label

const val LABELS_AREA = "метки"
const val TASK_LABEL_NAME = "type:task"
const val TASK_LABEL_COLOR = "0E8A16"
const val TASK_LABEL_DESCRIPTION = "Тип: задача — изменение с решением и PR"
const val BUG_LABEL_DESCRIPTION = "Тип: баг — работает не так, как должно"
const val LABELS_FOREIGN = "вне стандарта: epic, priority — тип задачи только type:*, перенос старой метки — " +
    "вручную: gh label edit <старая> --name type:…"

const val LABELS_FILE = "labels.yml"

/** `labels.yml` с комментарием и пустой строкой — их разбор пропускает. */
const val LABELS_TEXT = "# Метки типа задачи\n\n" +
    "- name: type:task\n  color: 0E8A16\n  description: \"Тип: задача — изменение с решением и PR\"\n" +
    "- name: type:bug\n  color: D73A4A\n  description: \"Тип: баг — работает не так, как должно\"\n"
const val LABELS_BAD_LINE_TEXT = "color: 0E8A16"
const val LABELS_BAD_LINE_MESSAGE = "labels.yml: «color: 0E8A16» — ожидается «- name: …» или «  ключ: значение»"
const val LABELS_MISSING_FIELD_TEXT = "- name: type:task\n  color: 0E8A16"
const val LABELS_MISSING_FIELD_MESSAGE = "labels.yml: у метки type:task нужны name, color и description"
const val LABELS_NAMELESS_TEXT = "- color: 0E8A16"
const val LABELS_NAMELESS_MESSAGE = "labels.yml: у метки без имени нужны name, color и description"

/** Описание с «: » без кавычек — невалидный YAML. */
const val LABELS_UNQUOTED_TEXT = "- name: type:task\n  color: 0E8A16\n  description: Тип: задача"
const val LABELS_UNQUOTED_MESSAGE = "labels.yml: «  description: Тип: задача» — значение с «: » или «#» — " +
    "в кавычках, без \" и \\"
const val LABELS_ESCAPED_TEXT = "- name: type:task\n  color: 0E8A16\n  description: \"Тип \\\" задача\""
const val LABELS_ESCAPED_MESSAGE = "labels.yml: «  description: \"Тип \\\" задача\"» — значение с «: » или «#» — " +
    "в кавычках, без \" и \\"

fun makeLowercaseColorLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = listOf(
            Label(
                name = TASK_LABEL_NAME,
                color = "0e8a16",
                description = TASK_LABEL_DESCRIPTION,
            ),
            makeBugLabel(),
        ),
        usedDefaults = emptySet(),
    )
}

fun makeOkLabelsResult(): StepResult {
    return makeLabelsResult(actions = emptyList(), messages = emptyList())
}

fun makeOtherDescriptionLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = listOf(
            Label(
                name = TASK_LABEL_NAME,
                color = TASK_LABEL_COLOR,
                description = "Задача",
            ),
            makeBugLabel(),
        ),
        usedDefaults = emptySet(),
    )
}

fun makeOtherColorLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = listOf(
            Label(
                name = TASK_LABEL_NAME,
                color = "FFFFFF",
                description = TASK_LABEL_DESCRIPTION,
            ),
            makeBugLabel(),
        ),
        usedDefaults = emptySet(),
    )
}

fun makeUpdateTaskLabelResult(): StepResult {
    return makeLabelsResult(
        actions = listOf(LabelAction.UpdateLabel(label = makeTaskLabel())),
        messages = emptyList(),
    )
}

fun makeEmptyRepositoryLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = emptyList(),
        usedDefaults = emptySet(),
    )
}

fun makeCreateAllLabelsResult(): StepResult {
    return makeLabelsResult(
        actions = listOf(
            LabelAction.CreateLabel(label = makeTaskLabel()),
            LabelAction.CreateLabel(label = makeBugLabel()),
        ),
        messages = emptyList(),
    )
}

fun makeDefaultsLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = listOf(
            makeTaskLabel(),
            Label(
                name = "bug",
                color = "d73a4a",
                description = "Something isn't working",
            ),
            makeBugLabel(),
            Label(
                name = "wontfix",
                color = "ffffff",
                description = "This will not be worked on",
            ),
        ),
        usedDefaults = setOf(element = "bug"),
    )
}

fun makeDeleteDefaultsResult(): StepResult {
    return makeLabelsResult(
        actions = listOf(
            LabelAction.DeleteLabel(name = "bug", isDestructive = true),
            LabelAction.DeleteLabel(name = "wontfix", isDestructive = false),
        ),
        messages = emptyList(),
    )
}

fun makeForeignLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = makeStandardLabels(),
        actual = listOf(
            Label(
                name = "priority",
                color = "fbca04",
                description = "",
            ),
            makeTaskLabel(),
            Label(
                name = "epic",
                color = "3e4b9e",
                description = "",
            ),
            makeBugLabel(),
        ),
        usedDefaults = emptySet(),
    )
}

fun makeForeignLabelsResult(): StepResult {
    return makeLabelsResult(
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = LABELS_FOREIGN)),
    )
}

fun makeStandardLabels(): List<Label> {
    return listOf(makeTaskLabel(), makeBugLabel())
}

private fun makeTaskLabel(): Label {
    return Label(
        name = TASK_LABEL_NAME,
        color = TASK_LABEL_COLOR,
        description = TASK_LABEL_DESCRIPTION,
    )
}

private fun makeBugLabel(): Label {
    return Label(
        name = "type:bug",
        color = "D73A4A",
        description = BUG_LABEL_DESCRIPTION,
    )
}

private fun makeLabelsResult(actions: List<Action>, messages: List<StepMessage>): StepResult {
    return StepResult(
        area = LABELS_AREA,
        actions = actions,
        messages = messages,
    )
}
