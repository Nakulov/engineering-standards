package io.github.nakulov.standards.task.git

const val BAD_SLUG_MESSAGE = "slug «Скрипты» — латиница в нижнем регистре, цифры и дефисы, до 40 знаков: task-scripts"

const val TASK_BRANCH = "task/13-task-scripts"

const val LONG_BRANCH = "long/13-task-scripts"

const val LONG_SLUG = "a-very-long-slug-that-does-not-fit-the-limit"

fun makeLongSlugMessage(): String {
    return "slug «a-very-long-slug-that-does-not-fit-the-limit» — латиница в нижнем регистре, цифры и дефисы, " +
        "до 40 знаков: task-scripts"
}

fun makeTaskBranch(): BranchName {
    return BranchName(issue = 13, slug = "task-scripts", long = false)
}

fun makeLongBranch(): BranchName {
    return BranchName(issue = 13, slug = "task-scripts", long = true)
}
