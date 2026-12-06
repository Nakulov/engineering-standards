package io.github.nakulov.standards.task.newtask

private const val FENCE = "---"
private const val TYPE_PREFIX = "type:"
private const val SEPARATOR = ","
private val LABELS = Regex(pattern = "^labels:\\s*\\[(.*)]\\s*$")

/** Шаблон задачи: метка типа из заголовка `labels: [type:task]` между строками `---`. */
object IssueTemplate {

    /** Папка шаблонов задач проекта — путь от корня репозитория. */
    const val FOLDER = ".github/ISSUE_TEMPLATE"

    /** Метка типа шаблона с текстом [text]; нет заголовка или метки `type:` в нём — `null`. */
    fun findTypeLabel(text: String): String? {
        if (!text.startsWith(FENCE)) return null
        return text.lines()
            .drop(n = 1)
            .takeWhile { line -> line.trim() != FENCE }
            .firstNotNullOfOrNull { line -> LABELS.matchEntire(line.trim()) }
            ?.groupValues
            ?.get(index = 1)
            ?.split(SEPARATOR)
            ?.map { label -> label.trim() }
            ?.firstOrNull { label -> label.startsWith(TYPE_PREFIX) }
    }
}
