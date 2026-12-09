package io.github.nakulov.standards.task.release

/** Коммит `dev` после прошлого выпуска: [subject] — заголовок PR со squash-слияния, [paths] — изменённые файлы. */
data class ReleaseCommit(
    val subject: String,
    val paths: List<String>,
)
