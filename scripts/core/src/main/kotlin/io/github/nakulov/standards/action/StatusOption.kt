package io.github.nakulov.standards.action

/**
 * Вариант поля Status на доске. [id] — id варианта на GitHub; `null` — новый, id выдаст GitHub. Текущий вариант
 * передаётся со своим id: без него GitHub выдаст новый, и задачи на нём потеряют статус.
 */
data class StatusOption(
    val name: String,
    val color: String,
    val description: String,
    val id: String? = null,
)
