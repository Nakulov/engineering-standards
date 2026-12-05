package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.TaskLifecycle
import io.github.nakulov.standards.rules.Rules
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.BranchName
import io.github.nakulov.standards.task.github.PrBody

private const val BRANCH_HINT = "task pr запускается из task/<N>-…"
private const val PULL_REQUEST_HINT = "сначала task pr --title … --body-file …"
private const val DONE_FOLDER = "plans/done"
private const val TITLE_SEPARATOR = "; "

/**
 * Факты `task pr`: [workspace] — рабочая папка; не ветка задачи или long-ветка — других фактов нет. [plans] — планы
 * ветки, только для PR в `dev` с `Closes`; [pullRequest] — PR текущей ветки; [task] — задача, только с `--ready` при
 * открытом PR; [base] — база PR; [body] — текст файла PR, `null` — файла нет.
 */
data class PrFacts(
    val workspace: Workspace,
    val plans: List<PlanFile> = emptyList(),
    val pullRequest: PullRequestFacts? = null,
    val task: TaskFacts? = null,
    val base: String? = null,
    val body: String? = null,
)

/**
 * Решение `task pr`. Публикация: план — из ветки при PR в `dev` с `Closes`, проверки по порядку, отправка ветки, PR —
 * новый черновик или обновление открытого. `--ready`: черновик — в ревью, статус — по таблице `pr --ready`. Отказ:
 * не ветка задачи, long-ветка; публикация — правки в рабочей папке, нет файла PR, PR ветки уже слит, текст не по
 * шаблону; `--ready` — нет PR, PR слит.
 */
fun PrFacts.decidePr(request: PrRequest): Decision {
    val refusal = Rules.findFirstRefusal(
        { Rules.findNotTaskBranchRefusal(workspace, hint = BRANCH_HINT) },
        { findLongBranchRefusal() },
    )
    if (refusal != null) return refusal
    return when (request) {
        is PrRequest.Publish -> decidePublish(request)
        PrRequest.Ready -> decideReady()
    }
}

private fun PrFacts.findLongBranchRefusal(): Decision.Refused? {
    val branch = parseBranch()
    if (!branch.long) return null
    return Decision.Refused(text = "из long-ветки PR в dev открывает task final ${branch.issue}")
}

// Вызывается после отказа «не ветка задачи»: имя ветки разбирается всегда.
private fun PrFacts.parseBranch(): BranchName {
    return checkNotNull(BranchName.parse(workspace.currentBranch))
}

// «PR уже слит» — до отправки ветки: факт PR известен до действий.
private fun PrFacts.decidePublish(request: PrRequest.Publish): Decision {
    val refusal = Rules.findFirstRefusal(
        { Rules.findUncommittedRefusal(workspace) },
        { findMissingBodyRefusal(request) },
        { Rules.findMergedPullRequestRefusal(pullRequest) },
    )
    if (refusal != null) return refusal
    // Отказ «нет файла PR» вернулся выше; базу сбор фактов ставит всегда у ветки задачи.
    return decideBody(
        request,
        checkNotNull(body),
        checkNotNull(base),
    )
}

private fun PrFacts.findMissingBodyRefusal(request: PrRequest.Publish): Decision.Refused? {
    if (body != null) return null
    return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите текст PR по шаблону")
}

// Текст не по шаблону — отказ PrBody: строка «что не так — что делать» уже в нём.
private fun PrFacts.decideBody(
    request: PrRequest.Publish,
    text: String,
    prBase: String,
): Decision {
    val issue = parseBranch().issue
    val link = if (request.isClosingIssue(prBase)) "Closes #$issue" else "Part of #$issue"
    val composed = try {
        PrBody.compose(
            text = text,
            link = link,
            checks = request.checks,
        )
    } catch (error: TaskError.Refusal) {
        return Decision.Refused(text = error.message.orEmpty())
    }
    val checks = request.checks.map { command -> CheckAction.RunCheck(command = command) }
    val publish = createPublish(
        request,
        prBase,
        composed,
    )
    val push = GitAction.PushBranch(branch = workspace.currentBranch)
    val actions = listOfNotNull<Action>(createArchive()) + checks + listOf(push, publish)
    return Decision.Proceed(actions = actions)
}

// Планы читались только для PR в dev с Closes: другие PR план не трогают.
private fun PrFacts.createArchive(): GitAction.ArchivePlans? {
    if (plans.isEmpty()) return null
    val titles = plans.joinToString(separator = TITLE_SEPARATOR) { plan -> plan.findTitle() }
    return GitAction.ArchivePlans(
        paths = plans.map { plan -> plan.path },
        doneFolder = "${workspace.mainRoot}/$DONE_FOLDER",
        message = "Убрать план: $titles",
    )
}

private fun PrFacts.createPublish(
    request: PrRequest.Publish,
    prBase: String,
    composed: String,
): PullRequestAction {
    val head = workspace.currentBranch
    val existing = pullRequest ?: return PullRequestAction.CreatePullRequest(
        base = prBase,
        head = head,
        title = request.title,
        body = composed,
    )
    return PullRequestAction.UpdatePullRequest(
        number = existing.number,
        head = head,
        title = request.title,
        body = composed,
    )
}

// Таблица pr --ready не отказывает: перевод в In review или заметка «PR не последний».
private fun PrFacts.decideReady(): Decision {
    val refusal = Rules.findFirstRefusal(
        {
            Rules.findMissingPullRequestRefusal(
                workspace.currentBranch,
                pullRequest,
                hint = PULL_REQUEST_HINT,
            )
        },
        { Rules.findMergedPullRequestRefusal(pullRequest) },
    )
    if (refusal != null) return refusal
    // Нет PR — отказ выше; при открытом PR сбор фактов читает задачу.
    val readyPullRequest = checkNotNull(pullRequest)
    val readyTask = checkNotNull(task)
    val status = TaskLifecycle.decideOnPullRequestReady(
        readyTask.number,
        readyTask.status,
        isLastPart = readyPullRequest.isClosingIssue,
    ) as Decision.Proceed
    val ready = PullRequestAction.MarkPullRequestReady(
        number = readyPullRequest.number,
        head = workspace.currentBranch,
    )
    return Decision.Proceed(actions = listOf<Action>(ready) + status.actions, notes = status.notes)
}
