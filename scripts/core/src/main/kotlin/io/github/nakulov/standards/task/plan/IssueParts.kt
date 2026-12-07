package io.github.nakulov.standards.task.plan

import io.github.nakulov.standards.task.cli.TaskError

private const val OPEN = "<!-- план -->"
private const val CLOSE = "<!-- /план -->"
private const val HEADING = "## "
private const val BODY_START = "начало тела"
private const val NEW_LINE = "\n"
private const val WINDOWS_NEW_LINE = "\r\n"
private val BOLD = Regex(pattern = "^\\*\\*([^*]+):\\*\\*$")

/**
 * Части плана в теле задачи: каждая — между метками `<!-- план -->` … `<!-- /план -->` в своём разделе. Повтор
 * заменяет содержимое меток; строки вне меток (груминг, ручные правки) не трогаются. Тело из веб-интерфейса GitHub
 * приходит с `\r\n` — переводы строк приводятся к `\n`, иначе метки не найдутся и блок задвоится. Раздела нет, метка
 * без пары или подраздел `**…:**` в файле частей — отказ [TaskError.Refusal]: подраздел внутри блока оборвал бы раздел
 * тела на повторе, его пишут разделом `## …`.
 */
internal object IssueParts {

    fun merge(
        body: String,
        parts: String,
        planLine: String,
    ): String {
        var lines = body.replace(oldValue = WINDOWS_NEW_LINE, newValue = NEW_LINE)
            .lines()
        val first = lines.indexOfFirst { line -> line.startsWith(prefix = HEADING) }
            .takeIf { index -> index >= 0 } ?: lines.size
        lines = makePlacedLines(
            lines = lines,
            start = 0,
            end = first,
            content = listOf(element = planLine),
            name = BODY_START,
        )
        findSections(text = parts).forEach { (name, content) ->
            refuseSubheadings(content)
            val heading = lines.indexOfFirst { line -> line.trim() == "$HEADING$name" || line.trim() == "**$name:**" }
            if (heading < 0) {
                throw TaskError.Refusal(message = "в задаче нет раздела «$name» — исправьте заголовок в файле частей")
            }
            val end = (heading + 1 until lines.size).firstOrNull { index -> isHeading(line = lines[index]) }
                ?: lines.size
            lines = makePlacedLines(
                lines = lines,
                start = heading + 1,
                end = end,
                content = content,
                name = name,
            )
        }
        return lines.joinToString(separator = NEW_LINE)
    }

    private fun refuseSubheadings(content: List<String>) {
        val subheading = content.firstNotNullOfOrNull { line -> BOLD.matchEntire(input = line.trim()) } ?: return
        val (line, name) = subheading.groupValues
        throw TaskError.Refusal(message = "в файле частей строка «$line» — пишите раздел «$HEADING$name»")
    }

    private fun makePlacedLines(
        lines: List<String>,
        start: Int,
        end: Int,
        content: List<String>,
        name: String,
    ): List<String> {
        val span = lines.subList(fromIndex = start, toIndex = end)
        val opens = span.count { line -> line == OPEN }
        val closes = span.count { line -> line == CLOSE }
        val open = span.indexOf(element = OPEN)
        val close = span.indexOf(element = CLOSE)
        if (opens != closes || opens > 1 || close < open) {
            throw TaskError.Refusal(message = "в разделе «$name» метка $OPEN без пары — поправьте тело задачи")
        }
        val block = listOf(element = OPEN) + content + CLOSE
        if (opens == 1) {
            return lines.take(n = start + open) + block + lines.drop(n = start + close + 1)
        }
        val last = span.indexOfLast { line -> line.isNotBlank() }
        val at = start + last + 1
        val gap = if (last >= 0) listOf(element = "") else emptyList()
        return lines.take(n = at) + gap + block + lines.drop(n = at)
    }

    private fun isHeading(line: String): Boolean {
        return line.startsWith(prefix = HEADING) || BOLD.matches(input = line.trim())
    }

    private fun findSections(text: String): List<Pair<String, List<String>>> {
        val result = mutableListOf<Pair<String, MutableList<String>>>()
        text.lines()
            .forEach { line ->
                if (line.startsWith(prefix = HEADING)) {
                    result += line.removePrefix(prefix = HEADING)
                        .trim() to mutableListOf()
                } else {
                    result.lastOrNull()
                        ?.second
                        ?.add(line)
                }
            }
        return result.map { (name, content) ->
            name to content.dropWhile { line -> line.isBlank() }
                .dropLastWhile { line -> line.isBlank() }
        }
    }
}
