package io.github.nakulov.standards.task.github

private const val HEADING = "## "
private val COMMENT = Regex(pattern = "<!--.*?-->", option = RegexOption.DOT_MATCHES_ALL)
private val SECTION_START = Regex(pattern = "(?m)^(?=$HEADING)")

/**
 * Описание этапа по шаблону этапа (`templates/github/stage.md`): веха создаётся только с заполненными разделами.
 * Пустой раздел пишется «Нет»; комментарии `<!-- … -->` за содержание не считаются.
 */
object StageBody {

    /** Разделы шаблона, которых в тексте нет или они пусты, — в порядке шаблона. */
    fun emptySections(template: String, text: String): List<String> {
        val filled = sections(text).filterValues { content -> content.isNotBlank() }
            .keys
        return sections(template).keys
            .filter { section -> section !in filled }
    }

    private fun sections(text: String): Map<String, String> {
        val parts = COMMENT.replace(input = text, replacement = "")
            .split(SECTION_START)
        return parts.filter { part -> part.startsWith(prefix = HEADING) }
            .associate { part ->
                val name = part.lineSequence()
                    .first()
                    .removePrefix(prefix = HEADING)
                    .trim()
                name to part.substringAfter(delimiter = "\n", missingDelimiterValue = "")
            }
    }
}
