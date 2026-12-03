package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

private const val MISSING = "нет"
private const val DIFFERENT = "отличается от стандарта"

/**
 * Копия файла стандарта в проекте: [target] — путь от корня репозитория, [standard] — текст эталона из папки
 * установки, [current] — текст в проекте, `null` — файла нет.
 */
data class FileCopy(
    val target: String,
    val standard: String,
    val current: String? = null,
)

/** Записи копий, которые расходятся с эталоном: файла нет или текст другой. Копию проект не правит. */
fun List<FileCopy>.toWrites(): List<FileAction.WriteFile> {
    return filter { copy -> copy.current != copy.standard }
        .map { copy ->
            FileAction.WriteFile(
                path = copy.target,
                content = copy.standard,
                state = if (copy.current == null) MISSING else DIFFERENT,
            )
        }
}
