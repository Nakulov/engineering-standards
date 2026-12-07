package io.github.nakulov.standards.task.stage

import io.github.nakulov.standards.fact.FactSource

/**
 * Аргументы `task stage create`: [title] — название вехи, [bodyPath] — файл описания, [templatePath] — шаблон
 * этапа плагина, оба — абсолютные пути; [due] — срок `ГГГГ-ММ-ДД`, `null` — без срока.
 */
data class StageRequest(
    val title: String,
    val bodyPath: String,
    val templatePath: String,
    val due: String? = null,
)

/** Факты решения [decideStage]. Шаблона нет — файл описания не читается: решение откажет. */
fun StageRequest.collectStageFacts(source: FactSource): StageFacts {
    val template = source.findFileText(templatePath) ?: return StageFacts()
    return StageFacts(template = template, body = source.findFileText(bodyPath))
}
