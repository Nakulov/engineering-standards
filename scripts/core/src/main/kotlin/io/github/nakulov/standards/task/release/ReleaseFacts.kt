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
 * Решение `task release`: тег выпуска на последний коммит `origin/dev` с заметками. Отказ: номер не `X.Y.Z`, нет файла
 * заметок или раздела «Что сделать проекту», номер не больше прошлого выпуска (первый — не меньше
 * [ReleaseVersion.FIRST]), тег прошлого выпуска не по формату, изменений нет, `check` не зелёный.
 */
fun ReleaseFacts.decideRelease(request: ReleaseRequest): Decision {
    val version = parseReleaseVersion(request.version)
        ?.takeIf { parsed -> parsed.devNumber == null }
        ?: return Decision.Refused(text = "${request.version} — не номер выпуска: нужен X.Y.Z, например 1.2.0")
    val refusal = Rules.findFirstRefusal(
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
    val tag = history.lastTag ?: return findFirstVersionRefusal(version)
    val last = parseReleaseTag(tag) ?: return history.createBadTagRefusal()
    if (version > last) return null
    val next = "${last.nextPatch()}, ${last.nextMinor()} или ${last.nextMajor()}"
    return Decision.Refused(text = "$version не больше прошлого выпуска $tag — возьмите $next")
}

// Первый выпуск выше старых сборок 1.0.<номер запуска>: иначе task update счёл бы их новее.
private fun findFirstVersionRefusal(version: ReleaseVersion): Decision.Refused? {
    if (version >= ReleaseVersion.FIRST) return null
    val text = "первый выпуск — не меньше ${ReleaseVersion.FIRST}: в GitHub Packages уже есть сборки 1.0.<N>"
    return Decision.Refused(text = text)
}

private fun ReleaseFacts.findNothingNewRefusal(): Decision.Refused? {
    if (history.commits.isNotEmpty()) return null
    return history.createNothingNewRefusal()
}
