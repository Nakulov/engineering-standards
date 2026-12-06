package io.github.nakulov.standards.task.newtask

import io.github.nakulov.standards.fact.FactSource

/**
 * Аргументы `task new`: [type] — тип задачи, [title] — заголовок, [bodyPath] — файл тела, абсолютный путь;
 * [blockedBy] — задачи-блокеры, [parent] — родитель подзадачи.
 */
data class NewRequest(
    val type: String,
    val title: String,
    val bodyPath: String,
    val blockedBy: List<Int>,
    val parent: Int? = null,
) {

    /** Шаблон типа — путь от корня репозитория. */
    val templatePath: String
        get() = "${IssueTemplate.FOLDER}/$type.md"
}

/** Факты решения [decideNew]. Шаблона типа нет — вместо тела читается список типов: решение откажет. */
fun NewRequest.collectNewFacts(source: FactSource): NewFacts {
    val template = source.findFileText(templatePath)
        ?: return NewFacts(templateTypes = source.getIssueTemplateTypes())
    return NewFacts(template = template, body = source.findFileText(bodyPath))
}
