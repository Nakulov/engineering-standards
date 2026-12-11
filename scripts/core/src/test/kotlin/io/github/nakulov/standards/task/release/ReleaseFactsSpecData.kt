package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction

const val RELEASE_COMMIT = "4f2a9c1e"
const val RELEASE_LAST_TAG = "v1.1.0"
const val RELEASE_VERSION = "1.2.0"
const val RELEASE_NOTES_PATH = "/work/notes.md"
const val RELEASE_NOTES = "## Что сделать проекту\n\nНичего\n\n## Новое\n\n- Команда task release (#410)\n"
const val RELEASE_NOTES_HINT = "составьте заметки: скилл /release или шаблон docs/commands/release-notes.md"

fun makeReleaseRequest(): ReleaseRequest {
    return ReleaseRequest(version = RELEASE_VERSION, notesPath = RELEASE_NOTES_PATH)
}

fun makeShortVersionRequest(): ReleaseRequest {
    return ReleaseRequest(version = "1.2", notesPath = RELEASE_NOTES_PATH)
}

fun makeDevVersionRequest(): ReleaseRequest {
    return ReleaseRequest(version = "1.2.0-dev.5", notesPath = RELEASE_NOTES_PATH)
}

fun makeFirstMajorRequest(): ReleaseRequest {
    return ReleaseRequest(version = "1.0.0", notesPath = RELEASE_NOTES_PATH)
}

fun makeFirstPatchRequest(): ReleaseRequest {
    return ReleaseRequest(version = "0.0.1", notesPath = RELEASE_NOTES_PATH)
}

fun makeZeroVersionRequest(): ReleaseRequest {
    return ReleaseRequest(version = "0.0.0", notesPath = RELEASE_NOTES_PATH)
}

fun makeReleaseHistory(lastTag: String?): ReleaseHistory {
    return makeHistory(lastTag, hasWorkflow = true)
}

fun makeReadyFacts(): ReleaseFacts {
    return makeFacts(lastTag = RELEASE_LAST_TAG, notes = RELEASE_NOTES)
}

fun makeFirstReleaseFacts(): ReleaseFacts {
    return makeFacts(lastTag = null, notes = RELEASE_NOTES)
}

fun makeNoNotesFacts(): ReleaseFacts {
    return makeFacts(lastTag = RELEASE_LAST_TAG, notes = null)
}

fun makeNoSectionFacts(): ReleaseFacts {
    return makeFacts(lastTag = RELEASE_LAST_TAG, notes = "## Новое\n\n- Команда task release (#410)\n")
}

fun makeSameVersionFacts(): ReleaseFacts {
    return makeFacts(lastTag = "v1.2.0", notes = RELEASE_NOTES)
}

fun makeBadTagFacts(): ReleaseFacts {
    return makeFacts(lastTag = "v1.x", notes = RELEASE_NOTES)
}

fun makeNothingNewFacts(): ReleaseFacts {
    return ReleaseFacts(
        history = ReleaseHistory(
            commit = RELEASE_COMMIT,
            commits = emptyList(),
            hasWorkflow = true,
            lastTag = RELEASE_LAST_TAG,
        ),
        checkState = CheckState.SUCCESS,
        notes = RELEASE_NOTES,
    )
}

fun makeFailedCheckFacts(): ReleaseFacts {
    return ReleaseFacts(
        history = makeReleaseHistory(lastTag = RELEASE_LAST_TAG),
        checkState = CheckState.FAILED,
        notes = RELEASE_NOTES,
    )
}

fun makeNoWorkflowFacts(): ReleaseFacts {
    return makeNoWorkflowReleaseFacts(notes = RELEASE_NOTES)
}

fun makeNoWorkflowNoNotesFacts(): ReleaseFacts {
    return makeNoWorkflowReleaseFacts(notes = null)
}

fun makeReleaseTagProceed(): Decision.Proceed {
    return makeTagProceed(tag = "v1.2.0")
}

fun makeFirstMajorProceed(): Decision.Proceed {
    return makeTagProceed(tag = "v1.0.0")
}

fun makeFirstPatchProceed(): Decision.Proceed {
    return makeTagProceed(tag = "v0.0.1")
}

fun makeZeroVersionRefusal(): Decision.Refused {
    return Decision.Refused(text = "выпусков нет — возьмите 0.0.1, 0.1.0 или 1.0.0")
}

fun makeNoNotesRefusal(): Decision.Refused {
    return Decision.Refused(text = "нет файла заметок /work/notes.md — $RELEASE_NOTES_HINT")
}

fun makeNoSectionRefusal(): Decision.Refused {
    return Decision.Refused(text = "в заметках нет раздела «Что сделать проекту» — $RELEASE_NOTES_HINT")
}

fun makeSameVersionRefusal(): Decision.Refused {
    return Decision.Refused(text = "1.2.0 не больше прошлого выпуска v1.2.0 — возьмите 1.2.1, 1.3.0 или 2.0.0")
}

fun makeBadTagReleaseRefusal(): Decision.Refused {
    return Decision.Refused(text = "тег v1.x не в формате vX.Y.Z — уберите его: git push origin --delete v1.x")
}

fun makeNothingNewReleaseRefusal(): Decision.Refused {
    return Decision.Refused(text = "в origin/dev нет изменений после v1.1.0 — выпускать нечего")
}

fun makeFailedCheckRefusal(): Decision.Refused {
    return Decision.Refused(text = "проверка check на последнем коммите origin/dev не прошла — почините dev")
}

fun makeShortVersionRefusal(): Decision.Refused {
    return Decision.Refused(text = "1.2 — не номер выпуска: нужен X.Y.Z, например 1.2.0")
}

fun makeDevVersionRefusal(): Decision.Refused {
    return Decision.Refused(text = "1.2.0-dev.5 — не номер выпуска: нужен X.Y.Z, например 1.2.0")
}

private fun makeTagProceed(tag: String): Decision.Proceed {
    val action = GitAction.PushReleaseTag(
        tag = tag,
        commit = RELEASE_COMMIT,
        notesFile = RELEASE_NOTES_PATH,
    )
    return Decision.Proceed(actions = listOf(element = action))
}

private fun makeHistory(lastTag: String?, hasWorkflow: Boolean): ReleaseHistory {
    return ReleaseHistory(
        commit = RELEASE_COMMIT,
        commits = listOf(
            element = ReleaseCommit(subject = "Команда task release (#410)", paths = listOf(element = "scripts/x.kt")),
        ),
        hasWorkflow = hasWorkflow,
        lastTag = lastTag,
    )
}

private fun makeFacts(lastTag: String?, notes: String?): ReleaseFacts {
    return ReleaseFacts(
        history = makeReleaseHistory(lastTag),
        checkState = CheckState.SUCCESS,
        notes = notes,
    )
}

private fun makeNoWorkflowReleaseFacts(notes: String?): ReleaseFacts {
    return ReleaseFacts(
        history = makeHistory(lastTag = RELEASE_LAST_TAG, hasWorkflow = false),
        checkState = CheckState.SUCCESS,
        notes = notes,
    )
}
