package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.PullRequestAction

const val PR_HANDLER_BASE = "dev"
const val PR_HANDLER_HEAD = "task/208-pr-core"
const val PR_HANDLER_TITLE = "task pr работает по схеме ядра"
const val PR_HANDLER_BODY = "Closes #208\n"
const val PR_HANDLER_NUMBER = 318
const val PR_HANDLER_URL = "https://github.com/owner/repo/pull/318"

fun makeHandlerCreate(): PullRequestAction.CreatePullRequest {
    return PullRequestAction.CreatePullRequest(
        base = PR_HANDLER_BASE,
        head = PR_HANDLER_HEAD,
        title = PR_HANDLER_TITLE,
        body = PR_HANDLER_BODY,
    )
}

fun makeHandlerCreateReady(): PullRequestAction.CreatePullRequest {
    return PullRequestAction.CreatePullRequest(
        base = PR_HANDLER_BASE,
        head = PR_HANDLER_HEAD,
        title = PR_HANDLER_TITLE,
        body = PR_HANDLER_BODY,
        isDraft = false,
    )
}

fun makeHandlerUpdate(): PullRequestAction.UpdatePullRequest {
    return PullRequestAction.UpdatePullRequest(
        number = PR_HANDLER_NUMBER,
        head = PR_HANDLER_HEAD,
        title = PR_HANDLER_TITLE,
        body = PR_HANDLER_BODY,
    )
}

fun makeHandlerReady(): PullRequestAction.MarkPullRequestReady {
    return PullRequestAction.MarkPullRequestReady(number = PR_HANDLER_NUMBER, head = PR_HANDLER_HEAD)
}
