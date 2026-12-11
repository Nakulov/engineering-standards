package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.rules.Rules

private const val ACTIONS_SECTION = "## Что сделать проекту"
private const val NOTES_HINT = "составьте заметки: скилл /release или шаблон docs/commands/release-notes.md"

/**
 * Факты `task release`: [history] — история выпуска на `origin/dev`, [checkState] — проверка `check` на её
 * последнем коммите, [notes] — текст файла заметок, `null` — файла нет.
 */
data class ReleaseFacts(
    val history: ReleaseHistory,
    val checkState: CheckState,
    val notes: String? = null,
)

/**
 * Решение `task release`: тег выпуска на последний коммит `origin/dev` с заметками. Отказ: номер не `X.Y.Z`, нет
 * workflow выпуска, нет файла заметок или раздела «Что сделать проекту», номер не больше прошлого выпуска (выпусков
 * нет — не больше [ReleaseVersion.NONE]), тег прошлого выпуска не по формату, изменений нет, `check` не зелёный.
 */
fun ReleaseFacts.decideRelease(request: ReleaseRequest): Decision {
    val version = parseReleaseVersion(request.version)
        ?.takeIf { parsed -> parsed.devNumber == null }
        ?: return Decision.Refused(text = "${request.version} — не номер выпуска: нужен X.Y.Z, например 1.2.0")
    val refusal = Rules.findFirstRefusal(
        { findNoWorkflowRefusal() },
        { findNotesRefusal(request) },
        { findOldVersionRefusal(version) },
        { findNothingNewRefusal() },
        { checkState.findRefusal() },
    )
    if (refusal != null) return refusal
    val tag = GitAction.PushReleaseTag(
        tag = version.toTag(),
        commit = history.commit,
        notesFile = request.notesPath,
    )
    return Decision.Proceed(actions = listOf(element = tag))
}

private fun ReleaseFacts.findNotesRefusal(request: ReleaseRequest): Decision.Refused? {
    val text = notes ?: return Decision.Refused(text = "нет файла заметок ${request.notesPath} — $NOTES_HINT")
    if (ACTIONS_SECTION in text) return null
    return Decision.Refused(text = "в заметках нет раздела «Что сделать проекту» — $NOTES_HINT")
}

private fun ReleaseFacts.findOldVersionRefusal(version: ReleaseVersion): Decision.Refused? {
    val tag = history.lastTag ?: return findNoReleaseRefusal(version)
    val last = parseReleaseTag(tag) ?: return history.createBadTagRefusal()
    if (version > last) return null
    return createOldVersionRefusal(text = "$version не больше прошлого выпуска $tag", last = last)
}

// Выпусков нет — прошлым считается NONE: подходит любой X.Y.Z старше 0.0.0.
private fun findNoReleaseRefusal(version: ReleaseVersion): Decision.Refused? {
    if (version > ReleaseVersion.NONE) return null
    return createOldVersionRefusal(text = "выпусков нет", last = ReleaseVersion.NONE)
}

private fun createOldVersionRefusal(text: String, last: ReleaseVersion): Decision.Refused {
    val next = "${last.nextPatch()}, ${last.nextMinor()} или ${last.nextMajor()}"
    return Decision.Refused(text = "$text — возьмите $next")
}

private fun ReleaseFacts.findNothingNewRefusal(): Decision.Refused? {
    if (history.commits.isNotEmpty()) return null
    return history.createNothingNewRefusal()
}

private fun ReleaseFacts.findNoWorkflowRefusal(): Decision.Refused? {
    if (history.hasWorkflow) return null
    return createNoWorkflowRefusal()
}
