package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.fact.FactSource

/** Аргументы `task release <версия> --notes-file <файл>`: [notesPath] — файл заметок, абсолютный путь. */
data class ReleaseRequest(
    val version: String,
    val notesPath: String,
)

/** Факты решения [decideRelease]: история `origin/dev`, `check` её последнего коммита, текст заметок. */
fun ReleaseRequest.collectReleaseFacts(source: FactSource): ReleaseFacts {
    val history = source.getReleaseHistory()
    return ReleaseFacts(
        history = history,
        checkState = source.getCheckState(history.commit),
        notes = source.findFileText(notesPath),
    )
}
