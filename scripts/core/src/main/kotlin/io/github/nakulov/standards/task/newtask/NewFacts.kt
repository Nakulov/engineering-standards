package io.github.nakulov.standards.task.newtask

/**
 * Факты `task new`: [template] — текст шаблона типа, `null` — шаблона нет; [templateTypes] — типы проекта, только
 * без шаблона; [body] — текст файла тела, `null` — файла нет.
 */
data class NewFacts(
    val templateTypes: List<String> = emptyList(),
    val template: String? = null,
    val body: String? = null,
)
