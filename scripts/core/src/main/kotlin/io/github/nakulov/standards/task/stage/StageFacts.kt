package io.github.nakulov.standards.task.stage

/**
 * Факты `task stage create`: [template] — текст шаблона этапа, `null` — шаблона нет; [body] — текст файла описания,
 * `null` — файла нет или шаблона нет (файл тогда не читается).
 */
data class StageFacts(
    val template: String? = null,
    val body: String? = null,
)
