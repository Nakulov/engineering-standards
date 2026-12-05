package io.github.nakulov.standards.task.done

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.git.BranchName

private const val FINAL_SLUG = "final"

/** Аргументы `task done`: их нет — ветка задачи и её PR берутся из текущей папки. */
data object DoneRequest

/**
 * Факты решения [decideDone]. Не ветка задачи — только рабочая папка: решение откажет. Long-ветка читается только из
 * ветки итогового PR `task/<N>-final`, копия — только при запуске из копии.
 */
fun DoneRequest.collectDoneFacts(source: FactSource): DoneFacts {
    val workspace = source.getWorkspace()
    val branch = BranchName.parse(workspace.currentBranch) ?: return DoneFacts(workspace = workspace)
    val isFinal = !branch.long && branch.slug == FINAL_SLUG
    val longBranch = if (isFinal) source.findLongBranch(branch.issue) else null
    return DoneFacts(
        workspace = workspace,
        isFinal = isFinal,
        pullRequest = source.findPullRequest(workspace.currentBranch),
        task = source.getTask(branch.issue),
        longBranch = longBranch,
        copy = if (workspace.isWorktree) source.getCopy(findCopySlug(branch, longBranch)) else null,
    )
}

// Ветка final открывается в копии своей long-ветки: копия — по её slug.
private fun findCopySlug(branch: BranchName, longBranch: BranchFacts?): String {
    val longName = longBranch?.name ?: return branch.slug
    // Имя long-ветки git отдаёт по шаблону long/<N>-*: оно всегда разбирается.
    return checkNotNull(BranchName.parse(longName)).slug
}
