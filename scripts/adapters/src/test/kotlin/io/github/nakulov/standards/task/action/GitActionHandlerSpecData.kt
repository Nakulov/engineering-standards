package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction

const val GIT_HANDLER_BRANCH = "dev"
const val GIT_HANDLER_MESSAGE = "Начальная настройка по стандарту"

fun makeGitHandlerPaths(): List<String> {
    return listOf(".github", ".editorconfig")
}

fun makeGitHandlerFirstCommit(): GitAction.CommitFirst {
    return GitAction.CommitFirst(
        branch = GIT_HANDLER_BRANCH,
        message = GIT_HANDLER_MESSAGE,
        paths = makeGitHandlerPaths(),
    )
}

fun makeGitHandlerPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = GIT_HANDLER_BRANCH)
}

const val GIT_HANDLER_COMMIT_TITLE = "Добавить task commit"
const val GIT_HANDLER_MESSAGE_FILE = "/work/message.txt"

fun makeGitHandlerCommit(): GitAction.CommitPaths {
    return GitAction.CommitPaths(
        title = GIT_HANDLER_COMMIT_TITLE,
        paths = makeGitHandlerPaths(),
        messageFile = GIT_HANDLER_MESSAGE_FILE,
    )
}
