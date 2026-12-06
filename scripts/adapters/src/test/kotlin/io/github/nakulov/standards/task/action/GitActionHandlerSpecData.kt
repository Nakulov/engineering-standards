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

const val PLAN_HANDLER_COMMON_DIR = "/repo/.git"
const val PLAN_HANDLER_SLUG = "groomed-plan-core"
const val PLAN_HANDLER_PLAN_PATH = "plans/groomed-plan-core.md"
const val PLAN_HANDLER_BRANCH = "long/205-groomed-plan-core"
const val PLAN_HANDLER_REMOTE = "origin/long/205-groomed-plan-core"
const val PLAN_HANDLER_DEV = "origin/dev"
const val PLAN_HANDLER_TEMP = "/repo/.git/task-plan/groomed-plan-core"
const val PLAN_HANDLER_SOURCE = "/repo/plans/groomed-plan-core.md"
const val PLAN_HANDLER_COPY = "/repo/.git/task-plan/groomed-plan-core/plans/groomed-plan-core.md"
const val PLAN_HANDLER_TEXT = "# Команды groomed и plan по схеме ядра\n"
const val PLAN_HANDLER_ADD_MESSAGE = "Добавить план: Команды groomed и plan по схеме ядра"
const val PLAN_HANDLER_UPDATE_MESSAGE = "Обновить план: Команды groomed и plan по схеме ядра"
const val PLAN_HANDLER_HEAD = "3f1c2a9d0b7e4c5a8f6e2d1b0a9c8e7f6d5c4b3a"
const val PLAN_HANDLER_PUSH_FAILURE = "git push: сбой"
const val PLAN_HANDLER_REMOVE_FAILURE = "git worktree remove: сбой"
const val PLAN_HANDLER_COMMIT_FAILURE = "git commit: сбой"
const val PLAN_COPY_LEFT_MESSAGE = "копия /repo/.git/task-plan/groomed-plan-core не удалена — удалите: " +
    "git worktree remove --force /repo/.git/task-plan/groomed-plan-core"
const val PLAN_NOT_COPIED_MESSAGE = "/repo/plans/groomed-plan-core.md: не скопирован в " +
    "/repo/.git/task-plan/groomed-plan-core"

// Ветки в origin нет: копия от origin/dev, локальной нет.
fun makeNewPlanSave(): GitAction.SavePlan {
    return GitAction.SavePlan(
        branch = PLAN_HANDLER_BRANCH,
        slug = PLAN_HANDLER_SLUG,
        planPath = PLAN_HANDLER_PLAN_PATH,
        base = PLAN_HANDLER_DEV,
        message = PLAN_HANDLER_ADD_MESSAGE,
        isMovingLocal = false,
    )
}

// Ветка в origin, локальная отстала: копия от origin/<ветка>, локальная переводится.
fun makeBehindPlanSave(): GitAction.SavePlan {
    return GitAction.SavePlan(
        branch = PLAN_HANDLER_BRANCH,
        slug = PLAN_HANDLER_SLUG,
        planPath = PLAN_HANDLER_PLAN_PATH,
        base = PLAN_HANDLER_REMOTE,
        message = PLAN_HANDLER_UPDATE_MESSAGE,
        isMovingLocal = true,
    )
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
