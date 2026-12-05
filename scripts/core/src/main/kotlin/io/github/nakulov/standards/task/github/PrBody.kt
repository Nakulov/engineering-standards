package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError

private const val AUTOMATIC = "**Автоматически:**"
private const val NO_CHECKS = "$AUTOMATIC нет"
private const val OPEN = "<!--"
private const val CLOSE = "-->"
private const val FENCE = "```"
private const val NEW_LINE = "\n"
private const val NO_END = -1
private val LINK = Regex(pattern = "^(Closes|Part of) #[0-9]*$")

/**
 * Тело PR из текста по шаблону PR: связь с задачей (`Closes #N` или `Part of #N`) — на месте заготовки `Closes #`
 * шаблона, без неё — первой строкой; строка «**Автоматически:**» — пройденные проверки. Комментарии на всю строку вне
 * блоков кода вырезаются: это подсказки шаблона, а тело PR — тело squash-коммита. Остальное — как написано.
 */
object PrBody {

    /** Нет строки «**Автоматически:**» — [TaskError.Refusal]: текст написан не по шаблону PR. */
    fun compose(
        text: String,
        link: String,
        checks: List<String>,
    ): String {
        val textLines = text.trim()
            .lines()
        val lines = createLinesWithLink(findLinesWithoutComments(textLines), link)
        val automatic = lines.indexOfFirst { line -> line.startsWith(AUTOMATIC) }
        if (automatic < 0) {
            throw TaskError.Refusal(message = "в тексте PR нет строки «$AUTOMATIC» — пишите тело по шаблону PR")
        }
        val passed = checks.map { check -> "- `$check` — прошла" }
        val results = if (checks.isEmpty()) listOf(NO_CHECKS) else listOf(AUTOMATIC) + passed
        val body = lines.take(automatic) + results + lines.drop(automatic + 1)
        return body.joinToString(separator = NEW_LINE) + NEW_LINE
    }

    private fun findLinesWithoutComments(lines: List<String>): List<String> {
        val result = mutableListOf<String>()
        var isInFence = false
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            if (hasMarker(line, FENCE)) {
                isInFence = !isInFence
            }
            val end = if (isInFence) NO_END else findCommentEnd(lines, index)
            if (end == NO_END) {
                result += line
                index += 1
            } else {
                index = findIndexAfterComment(
                    result,
                    lines,
                    end,
                )
            }
        }
        return result
    }

    // Маркер — в начале строки после отступа.
    private fun hasMarker(line: String, marker: String): Boolean {
        return line.trimStart()
            .startsWith(marker)
    }

    // Комментарий шаблона — от <!-- в начале строки до --> в конце строки, можно через строки; текст после --> —
    // уже не подсказка, строка остаётся.
    private fun findCommentEnd(lines: List<String>, start: Int): Int {
        if (!hasMarker(lines[start], OPEN)) return NO_END
        val end = (start until lines.size).firstOrNull { index -> CLOSE in lines[index] } ?: return NO_END
        val line = lines[end].trimEnd()
        return if (line.indexOf(CLOSE) == line.length - CLOSE.length) end else NO_END
    }

    // Пустая строка после вырезанного комментария не удваивает пустую перед ним.
    private fun findIndexAfterComment(
        result: List<String>,
        lines: List<String>,
        end: Int,
    ): Int {
        val previous = result.lastOrNull()
        val next = lines.getOrNull(end + 1)
        val isBlankAround = previous.isNullOrBlank() && next?.isBlank() == true
        return if (isBlankAround) end + 2 else end + 1
    }

    private fun createLinesWithLink(lines: List<String>, link: String): List<String> {
        val index = lines.indexOfFirst { line -> LINK.matches(line) }
        if (index < 0) return listOf(link) + lines
        return lines.take(index) + link + lines.drop(index + 1)
    }
}
