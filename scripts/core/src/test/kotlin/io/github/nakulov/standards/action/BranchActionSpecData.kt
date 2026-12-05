package io.github.nakulov.standards.action

const val TASK_BRANCH_NAME = "task/13-task-scripts"
const val TASK_BRANCH_DEV = "origin/dev"
const val TASK_BRANCH_COPY = "/repo/.worktrees/task-scripts"
const val TASK_BRANCH_LONG = "long/5-big"
const val TASK_BRANCH_CREATE_DESCRIPTION = "создать task/13-task-scripts от origin/dev"
const val TASK_BRANCH_CREATE_REPORT = "ветка task/13-task-scripts от origin/dev"
const val TASK_BRANCH_CREATE_COPY_DESCRIPTION = "создать task/13-task-scripts от origin/dev в копии " +
    "/repo/.worktrees/task-scripts"
const val TASK_BRANCH_CREATE_COPY_REPORT = "ветка task/13-task-scripts от origin/dev — копия " +
    "/repo/.worktrees/task-scripts"
const val TASK_BRANCH_SWITCH_DESCRIPTION = "переключиться на task/13-task-scripts"
const val TASK_BRANCH_SWITCH_REPORT = "переключился на task/13-task-scripts"
const val TASK_BRANCH_FAST_FORWARD_DESCRIPTION = "перемотать task/13-task-scripts до origin/task/13-task-scripts"
const val TASK_BRANCH_FAST_FORWARD_REPORT = "task/13-task-scripts перемотана до origin/task/13-task-scripts"
const val TASK_BRANCH_FAST_FORWARD_COPY_DESCRIPTION = "перемотать task/13-task-scripts до " +
    "origin/task/13-task-scripts в копии /repo/.worktrees/task-scripts"
const val TASK_BRANCH_FAST_FORWARD_COPY_REPORT = "task/13-task-scripts перемотана до " +
    "origin/task/13-task-scripts в копии /repo/.worktrees/task-scripts"
const val TASK_BRANCH_ADD_COPY_DESCRIPTION = "открыть task/13-task-scripts в копии /repo/.worktrees/task-scripts"
const val TASK_BRANCH_ADD_COPY_REPORT = "ветка task/13-task-scripts — копия /repo/.worktrees/task-scripts"
const val TASK_BRANCH_SWITCH_COPY_DESCRIPTION = "переключить копию /repo/.worktrees/task-scripts на " +
    "task/13-task-scripts"
const val TASK_BRANCH_SWITCH_COPY_REPORT = "копия /repo/.worktrees/task-scripts переключена на task/13-task-scripts"
const val TASK_BRANCH_SET_BASE_DESCRIPTION = "записать базу task/13-task-scripts: long/5-big"
const val TASK_BRANCH_SET_BASE_REPORT = "база task/13-task-scripts — long/5-big: PR пойдёт в неё"
const val TASK_BRANCH_UPDATE_DEV_DESCRIPTION = "обновить dev до origin/dev"
const val TASK_BRANCH_UPDATE_DEV_REPORT = "dev обновлён до origin/dev"
const val TASK_BRANCH_DETACH_COPY_DESCRIPTION = "отсоединить копию на origin/dev"
const val TASK_BRANCH_DETACH_COPY_REPORT = "worktree отсоединён на origin/dev, dev не тронут"

fun makeTaskBranchCreate(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(branch = TASK_BRANCH_NAME, base = TASK_BRANCH_DEV)
}

fun makeCopyBranchCreate(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(
        branch = TASK_BRANCH_NAME,
        base = TASK_BRANCH_DEV,
        copy = TASK_BRANCH_COPY,
    )
}

fun makeTaskBranchSwitch(): BranchAction.SwitchBranch {
    return BranchAction.SwitchBranch(branch = TASK_BRANCH_NAME)
}

fun makeTaskFastForward(): BranchAction.FastForward {
    return BranchAction.FastForward(branch = TASK_BRANCH_NAME)
}

fun makeCopyFastForward(): BranchAction.FastForward {
    return BranchAction.FastForward(branch = TASK_BRANCH_NAME, copy = TASK_BRANCH_COPY)
}

fun makeTaskCopyAdd(): BranchAction.AddCopy {
    return BranchAction.AddCopy(copy = TASK_BRANCH_COPY, branch = TASK_BRANCH_NAME)
}

fun makeTaskCopySwitch(): BranchAction.SwitchCopy {
    return BranchAction.SwitchCopy(copy = TASK_BRANCH_COPY, branch = TASK_BRANCH_NAME)
}

fun makeTaskBaseSet(): BranchAction.SetBase {
    return BranchAction.SetBase(branch = TASK_BRANCH_NAME, base = TASK_BRANCH_LONG)
}
