package io.github.nakulov.standards.task.release

import io.github.nakulov.standards.action.Decision

private const val PATH_SEPARATOR = '/'
private const val PARTS_SEPARATOR = ", "
private const val NO_WORKFLOW_HINT = "тегу нечего запускать: образец — README «Подключение», шаг «Выпуск»"

/**
 * История выпуска на `origin/dev`: [commit] — последний коммит, [commits] — коммиты после прошлого выпуска от новых
 * к старым, [hasWorkflow] — на [commit] есть [WORKFLOW_PATH], [lastTag] — тег прошлого выпуска, `null` — выпусков
 * не было.
 */
data class ReleaseHistory(
    val commit: String,
    val commits: List<ReleaseCommit>,
    val hasWorkflow: Boolean,
    val lastTag: String? = null,
) {

    companion object {

        /** Workflow выпуска проекта: его запускает тег; имя — часть договора «Общее и проектное». */
        const val WORKFLOW_PATH = ".github/workflows/release.yml"
    }
}

/**
 * Черновик выпуска — заметками, без действий: прошлый выпуск, номера следующего по уровням и коммиты с частями
 * репозитория — папками верхнего уровня их файлов. Текст заметок по черновику составляет скилл `/release`. Отказ:
 * нет workflow выпуска, изменений после прошлого выпуска нет, тег прошлого выпуска не по формату.
 */
fun ReleaseHistory.decideDraft(): Decision {
    if (!hasWorkflow) return createNoWorkflowRefusal()
    if (commits.isEmpty()) return createNothingNewRefusal()
    val versionNotes = findVersionNotes() ?: return createBadTagRefusal()
    val commitNotes = commits.map { commit -> toCommitNote(commit) }
    return Decision.Proceed(actions = emptyList(), notes = versionNotes + commitNotes)
}

/**
 * Отказ «выпускать нечего» — общий для черновика и выпуска. Изменений нет только после тега: без тега в историю
 * входит вся `origin/dev`, и она не пуста.
 */
internal fun ReleaseHistory.createNothingNewRefusal(): Decision.Refused {
    return Decision.Refused(text = "в origin/dev нет изменений после $lastTag — выпускать нечего")
}

/** Отказ: тег прошлого выпуска не `vX.Y.Z` — номер следующего от него не посчитать. */
internal fun ReleaseHistory.createBadTagRefusal(): Decision.Refused {
    return Decision.Refused(text = "тег $lastTag не в формате vX.Y.Z — уберите его: git push origin --delete $lastTag")
}

/** Отказ «нет workflow выпуска» — общий для черновика и выпуска: тег без него ничего не опубликует. */
internal fun createNoWorkflowRefusal(): Decision.Refused {
    return Decision.Refused(text = "в origin/dev нет ${ReleaseHistory.WORKFLOW_PATH} — $NO_WORKFLOW_HINT")
}

// Тега нет — прошлый выпуск NONE; тег не по формату — null.
private fun ReleaseHistory.findVersionNotes(): List<String>? {
    val tag = lastTag ?: return createNextNotes(heading = "выпусков нет", last = ReleaseVersion.NONE)
    val last = parseReleaseTag(tag) ?: return null
    return createNextNotes(heading = "прошлый выпуск: $tag", last = last)
}

private fun createNextNotes(heading: String, last: ReleaseVersion): List<String> {
    return listOf(
        heading,
        "следующий: patch ${last.nextPatch()}, minor ${last.nextMinor()}, major ${last.nextMajor()}",
    )
}

private fun toCommitNote(commit: ReleaseCommit): String {
    val parts = commit.paths.map { path -> path.substringBefore(PATH_SEPARATOR) }
        .distinct()
        .sorted()
        .joinToString(separator = PARTS_SEPARATOR)
    return "${commit.subject} — $parts"
}
