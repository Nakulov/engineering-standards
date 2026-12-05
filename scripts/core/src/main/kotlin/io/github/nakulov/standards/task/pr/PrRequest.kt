package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.git.BranchName

/** Аргументы `task pr`: [Publish] — открыть или обновить черновик PR, [Ready] — перевести черновик в ревью. */
sealed interface PrRequest {

    /**
     * [title] — заголовок PR, [bodyPath] — файл текста PR, абсолютный путь; [checks] — команды проверок по порядку;
     * [isPart] — `Part of` вместо `Closes`.
     */
    data class Publish(
        val title: String,
        val bodyPath: String,
        val checks: List<String>,
        val isPart: Boolean,
    ) : PrRequest

    data object Ready : PrRequest
}

/**
 * Факты решения [decidePr]. Не ветка задачи или long-ветка — только рабочая папка: решение откажет. С `--ready`
 * задача читается только при открытом PR; публикация читает планы ветки только для PR в `dev` с `Closes`.
 */
fun PrRequest.collectPrFacts(source: FactSource): PrFacts {
    val workspace = source.getWorkspace()
    val branch = BranchName.parse(workspace.currentBranch)
    if (branch == null || branch.long) return PrFacts(workspace = workspace)
    val pullRequest = source.findPullRequest(workspace.currentBranch)
    return when (this) {
        is PrRequest.Publish -> collectPublishFacts(
            source,
            workspace,
            pullRequest,
        )

        PrRequest.Ready -> PrFacts(
            workspace = workspace,
            pullRequest = pullRequest,
            task = if (pullRequest != null) source.getTask(branch.issue) else null,
        )
    }
}

/** PR закрывает задачу (`Closes`): база — `dev`, без `--part`. */
internal fun PrRequest.Publish.isClosingIssue(base: String): Boolean {
    return !isPart && base == InitialBranchFacts.DEV
}

// База — ветка, от которой начата ветка задачи (task start --from); нет — dev.
private fun PrRequest.Publish.collectPublishFacts(
    source: FactSource,
    workspace: Workspace,
    pullRequest: PullRequestFacts?,
): PrFacts {
    val base = source.getBranch(workspace.currentBranch)
        .base ?: InitialBranchFacts.DEV
    val plans = if (isClosingIssue(base)) collectPlans(source) else emptyList()
    return PrFacts(
        workspace = workspace,
        plans = plans,
        pullRequest = pullRequest,
        base = base,
        body = source.findFileText(bodyPath),
    )
}

private fun collectPlans(source: FactSource): List<PlanFile> {
    return source.getAddedPaths(BranchAction.DEV_BASE)
        .filter { path -> PlanFile.isPlanPath(path) }
        .map { path -> PlanFile(path = path, text = source.findFileText(path)) }
}
