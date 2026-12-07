package io.github.nakulov.standards.task.stage

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.rules.Rules
import io.github.nakulov.standards.task.github.StageBody

/**
 * Факты `task stage create`: [template] — текст шаблона этапа, `null` — шаблона нет; [body] — текст файла описания,
 * `null` — файла нет или шаблона нет (файл тогда не читается).
 */
data class StageFacts(
    val template: String? = null,
    val body: String? = null,
)

/**
 * Решение `task stage create`. Отказ: нет шаблона этапа, нет файла описания, в описании пусты разделы шаблона.
 * Иначе — одно действие: создать веху.
 */
fun StageFacts.decideStage(request: StageRequest): Decision {
    val refusal = Rules.findFirstRefusal(
        { findMissingTemplateRefusal(request) },
        { findMissingBodyRefusal(request) },
        { findEmptySectionsRefusal() },
    )
    if (refusal != null) return refusal
    // Отказы выше вернулись без шаблона и без файла: здесь оба есть.
    val create = GitHubAction.CreateStage(
        title = request.title,
        description = checkNotNull(body).trim(),
        due = request.due,
    )
    return Decision.Proceed(actions = listOf(element = create))
}

private fun StageFacts.findMissingTemplateRefusal(request: StageRequest): Decision.Refused? {
    if (template != null) return null
    return Decision.Refused(text = "нет шаблона этапа ${request.templatePath} — переустановите task")
}

private fun StageFacts.findMissingBodyRefusal(request: StageRequest): Decision.Refused? {
    if (body != null) return null
    return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите описание этапа по шаблону")
}

private fun StageFacts.findEmptySectionsRefusal(): Decision.Refused? {
    val empty = StageBody.emptySections(template = checkNotNull(template), text = checkNotNull(body))
    if (empty.isEmpty()) return null
    val names = empty.joinToString(separator = ", ") { section -> "«$section»" }
    return Decision.Refused(text = "в описании этапа пусты разделы: $names — заполните, пустой — «Нет»")
}
