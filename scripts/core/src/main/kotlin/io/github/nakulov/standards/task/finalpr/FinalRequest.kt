package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.git.BranchName
import io.github.nakulov.standards.task.pr.PlanFile

private const val FINAL_SLUG = "final"

/**
 * Аргументы `task final`: [issue] — номер long-задачи, [title] — заголовок PR, [bodyPath] — файл текста PR,
 * абсолютный путь; [checks] — команды проверок по порядку.
 */
data class FinalRequest(
    val issue: Int,
    val title: String,
    val bodyPath: String,
    val checks: List<String>,
) {

    /** Итоговая ветка `task/<N>-final`: по её slug `task done` узнаёт, что удалить вместе с long-веткой. */
    fun createFinalBranch(): String {
        return BranchName(issue = issue, slug = FINAL_SLUG, long = false).toString()
    }
}

// Команду зовут из long-ветки этой задачи или из её итоговой ветки.
internal fun FinalRequest.isLaunchBranch(current: String): Boolean {
    if (current == createFinalBranch()) return true
    val branch = BranchName.parse(current) ?: return false
    return branch.long && branch.issue == issue
}

/**
 * Факты решения [decideFinal]. Запуск не из long-ветки или final этой задачи — только рабочая папка; нет long-ветки —
 * рабочая папка и поиск ветки.
 */
fun FinalRequest.collectFinalFacts(source: FactSource): FinalFacts {
    val workspace = source.getWorkspace()
    if (!isLaunchBranch(workspace.currentBranch)) return FinalFacts(workspace = workspace)
    val longBranch = source.findLongBranch(issue) ?: return FinalFacts(workspace = workspace)
    val finalName = createFinalBranch()
    val finalBranch = source.getBranch(finalName)
    val pullRequest = source.findPullRequest(finalName)
    return FinalFacts(
        workspace = workspace,
        longBranch = longBranch,
        finalBranch = finalBranch,
        pullRequest = pullRequest,
        task = source.getTask(issue),
        plans = collectPlans(source, longBranch, finalBranch),
        body = source.findFileText(bodyPath),
    )
}

// Планы — из итоговой ветки: на повторе первый запуск уже убрал план из неё, а в long он остался, и уборка упала бы
// на отсутствующем файле. Итоговой ветки нет — она создаётся от origin/long, оттуда и читаем.
private fun collectPlans(
    source: FactSource,
    longBranch: BranchFacts,
    finalBranch: BranchFacts,
): List<PlanFile> {
    return source.getBranchAddedPaths(findPlansRef(longBranch, finalBranch), BranchAction.DEV_BASE)
        .filter { path -> PlanFile.isPlanPath(path) }
        .map { path -> PlanFile(path = path, text = source.findFileText(path)) }
}

private fun findPlansRef(longBranch: BranchFacts, finalBranch: BranchFacts): String {
    return when {
        finalBranch.hasLocal -> finalBranch.name
        finalBranch.hasRemote -> "origin/${finalBranch.name}"
        else -> "origin/${longBranch.name}"
    }
}
