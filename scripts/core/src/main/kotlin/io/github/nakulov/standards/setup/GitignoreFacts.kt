package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

private const val GITIGNORE = ".gitignore"

// Своя область, а не «файлы» шага копий стандарта: иначе вывод task setup --check повторяет строку [ok] файлы.
private const val AREA = GITIGNORE
private const val START = "# >>> engineering-standards"
private const val END = "# <<< engineering-standards"
private const val NOT_FOUND = -1
private const val NEW_LINE = "\n"
private const val SEPARATOR_LINE = ""
private const val UNPAIRED = "$GITIGNORE: метки блока без пары — поправьте вручную: $START … $END"
private const val MISSING = "нет общего блока"
private const val DIFFERENT = "общий блок отличается от стандарта"
private const val NOT_FIRST = "общий блок не в начале файла"

/** Факты `.gitignore`: [block] — общий блок стандарта без меток, [current] — текст файла, `null` — файла нет. */
data class GitignoreFacts(
    val block: String,
    val current: String? = null,
)

/**
 * Общий блок `.gitignore` — между метками, в начале файла: строки проекта идут после него и могут переопределить
 * общие через `!`. Блок не тот или не первый — запись блока и строк проекта без изменений; метки без пары —
 * отклонение: где кончается блок, решает человек.
 */
fun GitignoreFacts.decideGitignoreBlock(): StepResult {
    val lines = current?.lines()
        .orEmpty()
    val start = lines.indexOf(element = START)
    val end = lines.indexOf(element = END)
    if ((start == NOT_FOUND) != (end == NOT_FOUND) || end < start) {
        val message = StepMessage(kind = MessageKind.DEVIATION, text = UNPAIRED)
        return StepResult(
            area = AREA,
            actions = emptyList(),
            messages = listOf(message),
        )
    }
    val blockLines = block.trimEnd()
        .lines()
    val expected = listOf(START) + blockLines + END
    val found = if (start == NOT_FOUND) emptyList() else lines.subList(fromIndex = start, toIndex = end + 1)
    val state = findState(start, isSame = found == expected)
    val actions = if (state == null) {
        emptyList()
    } else {
        val project = findProjectLines(
            lines,
            start,
            end,
        )
        listOf(
            makeWrite(
                expected,
                project,
                state,
            ),
        )
    }
    return StepResult(
        area = AREA,
        actions = actions,
        messages = emptyList(),
    )
}

// Блок совпадает и первый — null: писать нечего.
private fun findState(start: Int, isSame: Boolean): String? {
    return when {
        start == NOT_FOUND -> MISSING
        !isSame -> DIFFERENT
        start != 0 -> NOT_FIRST
        else -> null
    }
}

private fun findProjectLines(
    lines: List<String>,
    start: Int,
    end: Int,
): List<String> {
    val rest = if (start == NOT_FOUND) {
        lines
    } else {
        lines.subList(fromIndex = 0, toIndex = start) + lines.drop(n = end + 1)
    }
    return rest.dropWhile { line -> line.isBlank() }
        .dropLastWhile { line -> line.isBlank() }
}

private fun makeWrite(
    expected: List<String>,
    project: List<String>,
    state: String,
): FileAction.WriteFile {
    val tail = if (project.isEmpty()) emptyList() else listOf(SEPARATOR_LINE) + project
    return FileAction.WriteFile(
        path = GITIGNORE,
        content = (expected + tail).joinToString(separator = NEW_LINE, postfix = NEW_LINE),
        state = state,
    )
}
