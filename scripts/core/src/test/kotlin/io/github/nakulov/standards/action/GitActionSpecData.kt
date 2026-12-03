package io.github.nakulov.standards.action

const val GIT_ACTION_BRANCH = "dev"
const val GIT_ACTION_MESSAGE = "Начальная настройка по стандарту"
const val GIT_ACTION_COMMIT_DESCRIPTION = "репозиторий пустой — первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_COMMIT_REPORT = "первый коммит в dev: .github, .editorconfig"
const val GIT_ACTION_PUSH_DESCRIPTION = "dev не отправлена в origin"
const val GIT_ACTION_PUSH_REPORT = "dev отправлена в origin"

fun makeDevFirstCommit(): GitAction.CommitFirst {
    return GitAction.CommitFirst(
        branch = GIT_ACTION_BRANCH,
        message = GIT_ACTION_MESSAGE,
        paths = listOf(".github", ".editorconfig"),
    )
}

fun makeDevPush(): GitAction.PushBranch {
    return GitAction.PushBranch(branch = GIT_ACTION_BRANCH)
}
