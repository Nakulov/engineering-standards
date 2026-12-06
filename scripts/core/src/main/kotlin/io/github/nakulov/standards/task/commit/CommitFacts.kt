package io.github.nakulov.standards.task.commit

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.rules.Rules
import io.github.nakulov.standards.task.pr.PlanFile

private const val NO_MESSAGE_HINT = "сначала запишите сообщение по шаблону задачи плана"
private const val NO_TITLE = "первая строка сообщения пуста — напишите, что сделано"
private const val NO_PLAN_TASK = "нет строки «Задача плана: …», добавьте заголовок задачи плана"
private const val NO_FILES = "раздел «Файлы:» пуст — перечислите файлы строками «- `путь` — что изменено»"

/**
 * Факты `task commit`: [changes] — изменённые пути рабочей папки, [addedPaths] — добавленные в ветке относительно
 * `origin/dev`, [message] — текст файла сообщения, `null` — файла нет.
 */
data class CommitFacts(
    val changes: List<String> = emptyList(),
    val addedPaths: List<String> = emptyList(),
    val message: String? = null,
)

/**
 * Решение `task commit`: коммит путей из «Файлов:» и изменённых планов. Отказ: нет файла сообщения, пустая первая
 * строка, в ветке план, а строки «Задача плана» нет, пустой раздел «Файлы:», путь из него не изменён.
 */
fun CommitFacts.decideCommit(request: CommitRequest): Decision {
    val text = message
        ?: return Decision.Refused(text = "нет файла сообщения ${request.messagePath} — $NO_MESSAGE_HINT")
    val parsed = CommitMessage.parse(text)
    val refusal = Rules.findFirstRefusal(
        { findEmptyTitleRefusal(parsed) },
        { findMissingPlanTaskRefusal(parsed) },
        { findEmptyFilesRefusal(parsed) },
        { findUnchangedFileRefusal(parsed) },
    )
    if (refusal != null) return refusal
    return decideCommitPaths(request, parsed)
}

private fun CommitFacts.findEmptyTitleRefusal(message: CommitMessage): Decision.Refused? {
    if (message.title.isNotEmpty()) return null
    return Decision.Refused(text = NO_TITLE)
}

// «Задача плана» обязательна, только если в ветке есть план.
private fun CommitFacts.findMissingPlanTaskRefusal(message: CommitMessage): Decision.Refused? {
    if (message.planTask != null) return null
    val plan = addedPaths.firstOrNull { path -> PlanFile.isPlanPath(path) } ?: return null
    return Decision.Refused(text = "в ветке план `$plan` — $NO_PLAN_TASK")
}

private fun CommitFacts.findEmptyFilesRefusal(message: CommitMessage): Decision.Refused? {
    if (message.files.isNotEmpty()) return null
    return Decision.Refused(text = NO_FILES)
}

private fun CommitFacts.findUnchangedFileRefusal(message: CommitMessage): Decision.Refused? {
    val unchanged = message.files.firstOrNull { path -> path !in changes } ?: return null
    return Decision.Refused(text = "`$unchanged` не изменён или не существует — уберите из «Файлов»")
}

// Изменённый план идёт в коммит сам: отметки `[x]` не требуют строки в «Файлах».
private fun CommitFacts.decideCommitPaths(request: CommitRequest, message: CommitMessage): Decision {
    val plans = changes.filter { path -> PlanFile.isPlanPath(path) && path !in message.files }
    val commit = GitAction.CommitPaths(
        title = message.title,
        paths = message.files + plans,
        messageFile = request.messagePath,
    )
    return Decision.Proceed(actions = listOf(element = commit))
}
