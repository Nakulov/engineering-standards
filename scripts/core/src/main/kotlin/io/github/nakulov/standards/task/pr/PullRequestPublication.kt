package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.PrBody

private const val DONE_FOLDER = "plans/done"
private const val TITLE_SEPARATOR = "; "

// Что публикуем — общее у `task pr` и `task final`: head — ветка PR, base — её база, text — текст файла PR, link —
// «Closes #N» или «Part of #N»; plans — планы ветки, их нужно убрать до PR; pullRequest — открытый PR ветки;
// mainRoot — основная папка проекта, в ней копии планов; isDraft — PR открывается черновиком. Не KDoc: класс
// internal (KT-DOC-2).
internal data class PullRequestPublication(
    val head: String,
    val base: String,
    val title: String,
    val text: String,
    val link: String,
    val checks: List<String>,
    val plans: List<PlanFile>,
    val pullRequest: PullRequestFacts?,
    val mainRoot: String,
    val isDraft: Boolean,
)

// Отказ — текст не по шаблону PR: строка «что не так — что делать» уже в нём. Иначе действия по порядку: уборка
// планов, проверки, отправка ветки, PR — новый или обновление открытого.
internal fun PullRequestPublication.decidePublication(): Decision {
    val composed = try {
        PrBody.compose(
            text = text,
            link = link,
            checks = checks,
        )
    } catch (error: TaskError.Refusal) {
        return Decision.Refused(text = error.message.orEmpty())
    }
    val runChecks = checks.map { command -> CheckAction.RunCheck(command = command) }
    val push = GitAction.PushBranch(branch = head)
    val actions = listOfNotNull<Action>(createArchive()) + runChecks + listOf(push, createPublish(composed))
    return Decision.Proceed(actions = actions)
}

private fun PullRequestPublication.createArchive(): GitAction.ArchivePlans? {
    if (plans.isEmpty()) return null
    val titles = plans.joinToString(separator = TITLE_SEPARATOR) { plan -> plan.findTitle() }
    return GitAction.ArchivePlans(
        paths = plans.map { plan -> plan.path },
        doneFolder = "$mainRoot/$DONE_FOLDER",
        message = "Убрать план: $titles",
    )
}

private fun PullRequestPublication.createPublish(composed: String): PullRequestAction {
    val existing = pullRequest ?: return PullRequestAction.CreatePullRequest(
        base = base,
        head = head,
        title = title,
        body = composed,
        isDraft = isDraft,
    )
    return PullRequestAction.UpdatePullRequest(
        number = existing.number,
        head = head,
        title = title,
        body = composed,
    )
}
