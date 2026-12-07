package io.github.nakulov.standards.repochecks

// Раздел «Доска»: от заголовка `## Доска` до следующего заголовка `## ` или конца текста; группа 1 — тело раздела.
private const val SECTION_PATTERN = "^## Доска\\n(.*?)(?=^## |\\z)"

// Строка таблицы `| <статус> | …`: группа 1 — первая ячейка. Разделитель `|---|` не совпадает: после `|` нет пробела.
private const val ROW_PATTERN = "^\\| ([^|]+?) \\|"

// Первая ячейка заголовка таблицы — не статус.
private const val HEADER_CELL = "Статус"

// Ошибки раздела «Доска» памятки `docs/workflow.md` против названий статусов: статус из кода без строки в разделе и
// строка раздела без статуса в коде. Порядок: сначала статусы без строки — по списку, потом строки — по тексту.
fun findBoardErrors(workflow: String, statuses: List<String>): List<String> {
    val options = setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL)
    val section = Regex(pattern = SECTION_PATTERN, options = options).find(input = workflow)
        ?.let { match -> match.groupValues[1] }
        .orEmpty()
    val documented = Regex(pattern = ROW_PATTERN, option = RegexOption.MULTILINE).findAll(input = section)
        .map { match -> match.groupValues[1] }
        .filterNot { cell -> cell == HEADER_CELL }
        .toList()
    val undocumented = statuses.filterNot { status -> status in documented }
        .map { status -> "статус $status есть в коде, нет в разделе «Доска» docs/workflow.md" }
    val unknown = documented.filterNot { status -> status in statuses }
        .map { status -> "статус $status есть в разделе «Доска» docs/workflow.md, нет в коде" }
    return undocumented + unknown
}
