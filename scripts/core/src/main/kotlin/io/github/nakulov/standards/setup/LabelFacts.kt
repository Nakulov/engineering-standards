package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction.LabelAction
import io.github.nakulov.standards.action.Label
import io.github.nakulov.standards.task.cli.TaskError

private const val AREA = "метки"
private const val FOREIGN_HINT = "тип задачи только type:*, перенос старой метки — вручную: " +
    "gh label edit <старая> --name type:…"
private const val ITEM = "- "
private const val SEPARATOR = ": "
private const val QUOTE = "\""
private const val COMMENT = "#"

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

        /**
         * Метки из `labels.yml` [text]; [file] — имя файла в сообщении. Элемент начинается с `- name: …`, следом
         * строки `  ключ: значение`; `#` — комментарий. Формат читается без библиотеки YAML — у ядра нет
         * зависимостей, — но остаётся валидным YAML: значение с `: ` или `#` — в двойных кавычках, без экранирования
         * внутри. Сломанный эталон — [TaskError.Failure], код 2.
         */
        fun parseLabels(text: String, file: String): List<Label> {
            val items = mutableListOf<MutableMap<String, String>>()
            text.lines()
                .filter { line -> line.isNotBlank() }
                .filterNot { line ->
                    line.trimStart()
                        .startsWith(prefix = COMMENT)
                }
                .forEach { line -> addLine(items, line, file) }
            return items.map { item -> toLabel(item, file) }
        }
    }
}

// `- ключ: значение` открывает новую метку, `  ключ: значение` дописывает поле в последнюю.
private fun addLine(
    items: MutableList<MutableMap<String, String>>,
    line: String,
    file: String,
) {
    if (line.startsWith(prefix = ITEM)) {
        items += mutableMapOf()
    }
    val pair = line.removePrefix(prefix = ITEM)
        .trim()
    val current = items.lastOrNull()
    if (current == null || SEPARATOR !in pair) {
        throw TaskError.Failure(message = "$file: «$line» — ожидается «- name: …» или «  ключ: значение»")
    }
    current[pair.substringBefore(delimiter = SEPARATOR)] = parseValue(
        raw = pair.substringAfter(delimiter = SEPARATOR),
        line = line,
        file = file,
    )
}

private fun toLabel(item: Map<String, String>, file: String): Label {
    val name = item["name"]
    val color = item["color"]
    val description = item["description"]
    if (name == null || color == null || description == null) {
        throw TaskError.Failure(message = "$file: у метки ${name ?: "без имени"} нужны name, color и description")
    }
    return Label(
        name = name,
        color = color,
        description = description,
    )
}

private fun parseValue(
    raw: String,
    line: String,
    file: String,
): String {
    val isQuoted = raw.length >= 2 && raw.startsWith(prefix = QUOTE) && raw.endsWith(suffix = QUOTE)
    val inner = if (isQuoted) raw.substring(startIndex = 1, endIndex = raw.length - 1) else raw
    val isBroken = if (isQuoted) QUOTE in inner || "\\" in inner else SEPARATOR in raw || " $COMMENT" in raw
    if (isBroken) {
        throw TaskError.Failure(message = "$file: «$line» — значение с «: » или «#» — в кавычках, без \" и \\")
    }
    return inner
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
