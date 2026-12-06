package io.github.nakulov.standards.task.newtask

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.rules.Rules

private const val NO_TEMPLATES = "нет шаблонов"
private const val NO_LABEL = "нет метки типа — нужна строка labels: [type:…]"
private const val NO_BODY_HINT = "сначала запишите тело задачи по шаблону"

/**
 * Факты `task new`: [template] — текст шаблона типа, `null` — шаблона нет; [templateTypes] — типы проекта, только
 * без шаблона; [body] — текст файла тела, `null` — файла нет.
 */
data class NewFacts(
    val templateTypes: List<String> = emptyList(),
    val template: String? = null,
    val body: String? = null,
)

/** Решение `task new`: создать задачу с меткой типа. Отказ: нет шаблона типа, в нём нет метки типа, нет файла тела. */
fun NewFacts.decideNew(request: NewRequest): Decision {
    val refusal = Rules.findFirstRefusal(
        { findUnknownTypeRefusal(request) },
        { findMissingLabelRefusal(request) },
        { findMissingBodyRefusal(request) },
    )
    if (refusal != null) return refusal
    // Отказы вернулись выше: шаблон, метка типа и тело здесь есть.
    val create = GitHubAction.CreateTask(
        label = checkNotNull(IssueTemplate.findTypeLabel(checkNotNull(template))),
        title = request.title,
        body = checkNotNull(body),
        blockedBy = request.blockedBy,
        parent = request.parent,
    )
    return Decision.Proceed(actions = listOf(element = create))
}

private fun NewFacts.findUnknownTypeRefusal(request: NewRequest): Decision.Refused? {
    if (template != null) return null
    val known = templateTypes.joinToString()
        .ifEmpty { NO_TEMPLATES }
    return Decision.Refused(text = "нет шаблона ${request.templatePath} — типы: $known")
}

private fun NewFacts.findMissingLabelRefusal(request: NewRequest): Decision.Refused? {
    val text = template ?: return null
    if (IssueTemplate.findTypeLabel(text) != null) return null
    return Decision.Refused(text = "в заголовке ${request.templatePath} $NO_LABEL")
}

private fun NewFacts.findMissingBodyRefusal(request: NewRequest): Decision.Refused? {
    if (body != null) return null
    return Decision.Refused(text = "нет файла ${request.bodyPath} — $NO_BODY_HINT")
}
