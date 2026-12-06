package io.github.nakulov.standards.task.commit

/**
 * Факты `task commit`: [changes] — изменённые пути рабочей папки, [addedPaths] — добавленные в ветке относительно
 * `origin/dev`, [message] — текст файла сообщения, `null` — файла нет.
 */
data class CommitFacts(
    val changes: List<String> = emptyList(),
    val addedPaths: List<String> = emptyList(),
    val message: String? = null,
)
