package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.task.github.PullRequests
import jakarta.inject.Inject

/**
 * Выполнение действий над PR через `gh`. Итог — ссылка на PR из вывода `gh`: номер нового PR до выполнения не
 * известен. Перевод в ревью итога не даёт — номер PR уже в `report()`.
 */
class PullRequestActionHandler
@Inject constructor(
    private val pullRequests: PullRequests,
) {

    fun perform(action: PullRequestAction): String? {
        return when (action) {
            is PullRequestAction.CreatePullRequest -> createPullRequest(action)
            is PullRequestAction.UpdatePullRequest -> updatePullRequest(action)
            is PullRequestAction.MarkPullRequestReady -> markReady(action)
        }
    }

    private fun createPullRequest(action: PullRequestAction.CreatePullRequest): String {
        return pullRequests.create(
            base = action.base,
            head = action.head,
            title = action.title,
            body = action.body,
            draft = action.isDraft,
        )
    }

    private fun updatePullRequest(action: PullRequestAction.UpdatePullRequest): String {
        return pullRequests.edit(
            action.head,
            action.title,
            action.body,
        )
    }

    private fun markReady(action: PullRequestAction.MarkPullRequestReady): String? {
        pullRequests.ready(action.head)
        return null
    }
}
