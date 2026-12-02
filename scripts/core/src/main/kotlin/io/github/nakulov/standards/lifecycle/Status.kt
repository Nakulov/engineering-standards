package io.github.nakulov.standards.lifecycle

/**
 * Статус задачи на доске проекта. [title] — имя варианта поля Status на доске; единственный перечень статусов.
 */
enum class Status(
    val title: String,
) {
    BACKLOG(title = "Backlog"),
    GROOMED(title = "Groomed"),
    IN_PROGRESS(title = "In progress"),
    IN_REVIEW(title = "In review"),
    DONE(title = "Done"),
}
