package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.BoardAction
import io.github.nakulov.standards.action.StatusOption
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.cli.TaskError

private const val KEY_SEPARATOR = ":"
private const val COMMENT = "#"
private const val AREA = "доска"
private const val SEPARATOR = ", "
private const val NEW_OPTION_COLOR = "GRAY"
private val STANDARD_STATUSES: Set<String> = Status.entries.map { status -> status.title }
    .toSet()

/**
 * Доска репозитория: [linked] — доски, связанные с репозиторием; [owned] — все доски владельца, только когда
 * связанных нет; [template] — доска-шаблон из `board.yml`.
 */
data class BoardFacts(
    val repositoryId: String,
    val ownerId: String,
    val repositoryName: String,
    val linked: List<LinkedBoard>,
    val owned: List<OwnerBoard>,
    val template: BoardTemplate,
) {

    companion object {

        /**
         * Доска-шаблон из `board.yml` [text]: строки `owner: …` и `number: …`, `#` — комментарий; [file] — имя файла в
         * сообщении. Сломанный файл — [TaskError.Failure], код 2.
         */
        fun parseBoardTemplate(text: String, file: String): BoardTemplateAddress {
            val values = text.lines()
                .filter { line -> line.isNotBlank() && !line.startsWith(prefix = COMMENT) }
                .associate { line -> toPair(line) }
            val owner = values["owner"]
            val number = values["number"]?.toIntOrNull()
            if (owner.isNullOrEmpty() || number == null) {
                throw TaskError.Failure(message = "$file: нужны строки «owner: <владелец>» и «number: <номер доски>»")
            }
            return BoardTemplateAddress(owner = owner, number = number)
        }
    }
}

private fun toPair(line: String): Pair<String, String> {
    val key = line.substringBefore(delimiter = KEY_SEPARATOR)
        .trim()
    val value = line.substringAfter(delimiter = KEY_SEPARATOR)
        .trim()
    return key to value
}

/**
 * Доска: связанных больше одной — отклонение; нет — копия шаблона или связь свежей копии; одна — статусы и workflow.
 * Связать можно только несвязанную доску владельца с названием репозитория — ровно одну, без карточек и не шаблон:
 * иначе это может быть чужая доска, её привязывает человек.
 */
fun BoardFacts.decideBoardSetup(): StepResult {
    return when (linked.size) {
        0 -> decideMissingBoard()

        1 -> decideLinkedBoard(board = linked.single())

        else -> createDeviationResult(
            text = "с репозиторием связано досок: ${linked.size} — task работает с одной, лишние отвяжите",
        )
    }
}

// Шаблон — не кандидат: без задач и без связи он прошёл бы за свежую копию.
private fun BoardFacts.decideMissingBoard(): StepResult {
    val candidates = owned.filter { board ->
        board.title == repositoryName && board.linkedCount == 0 && board.id != template.id
    }
    val fresh = candidates.singleOrNull()
        ?.takeIf { board -> board.itemCount == 0 }
    val action = when {
        candidates.isEmpty() -> BoardAction.CopyBoard(
            templateId = template.id,
            ownerId = ownerId,
            title = repositoryName,
        )

        fresh != null -> BoardAction.LinkBoard(
            boardId = fresh.id,
            url = fresh.url,
            repositoryId = repositoryId,
        )

        else -> null
    }
    if (action != null) {
        return StepResult(
            area = AREA,
            actions = listOf(action),
            messages = emptyList(),
        )
    }
    val urls = candidates.joinToString(separator = SEPARATOR) { board -> board.url }
    return createDeviationResult(text = "несвязанные доски «$repositoryName»: $urls — привяжите вручную")
}

// Без поля Status статусы не сверить — остальное не проверяется.
private fun BoardFacts.decideLinkedBoard(board: LinkedBoard): StepResult {
    val field = board.statusField
        ?: return createDeviationResult(text = "на доске ${board.url} нет поля Status")
    val update = BoardAction.UpdateStatusOptions(fieldId = field.id, options = orderStatusOptions(field.options))
        .takeIf { action -> action.options.any { option -> option.id == null } }
    return StepResult(
        area = AREA,
        actions = listOfNotNull(update),
        messages = listOfNotNull(
            decideExtraStatuses(field.options),
            decideDisabledWorkflows(board),
        ),
    )
}

// Порядок вариантов — порядок колонок доски: статусы стандарта по порядку, затем статусы проекта. Текущие — со своими
// id: без id GitHub выдаст новые, и задачи потеряют статус.
private fun orderStatusOptions(current: List<StatusOption>): List<StatusOption> {
    val byName = current.associateBy { option -> option.name }
    val standard = Status.entries.map { status ->
        byName[status.title] ?: StatusOption(
            name = status.title,
            color = NEW_OPTION_COLOR,
            description = "",
        )
    }
    return standard + current.filter { option -> option.name !in STANDARD_STATUSES }
}

// Лишние статусы не удаляются: удаление сотрёт статус задачам на них.
private fun decideExtraStatuses(current: List<StatusOption>): StepMessage? {
    val extra = current.map { option -> option.name }
        .filter { name -> name !in STANDARD_STATUSES }
    if (extra.isEmpty()) return null
    val names = extra.joinToString(separator = SEPARATOR)
    return StepMessage(
        kind = MessageKind.NOTE,
        text = "статусы вне стандарта: $names — не удаляются: на них могут стоять задачи",
    )
}

// Workflow включает человек: API их не включает.
private fun BoardFacts.decideDisabledWorkflows(board: LinkedBoard): StepMessage? {
    val disabled = template.enabledWorkflows.filter { name -> name !in board.enabledWorkflows }
    if (disabled.isEmpty()) return null
    val names = disabled.joinToString(separator = SEPARATOR)
    return StepMessage(
        kind = MessageKind.DEVIATION,
        text = "выключены workflow: $names — включите: ${board.url}/workflows",
    )
}

private fun createDeviationResult(text: String): StepResult {
    return StepResult(
        area = AREA,
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = text)),
    )
}
