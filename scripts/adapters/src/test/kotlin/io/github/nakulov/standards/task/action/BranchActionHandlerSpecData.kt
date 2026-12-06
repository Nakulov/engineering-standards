package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.BranchAction

const val START_HANDLER_BRANCH = "task/13-task-scripts"
const val START_HANDLER_BASE = "origin/dev"
const val START_HANDLER_COPY = "/repo/.worktrees/task-scripts"
const val START_HANDLER_LONG = "long/5-big"
const val MERGE_HANDLER_REF = "origin/long/5-big"
const val MERGE_HANDLER_REFUSAL = "слияние origin/long/5-big в task/13-task-scripts не прошло — разрешите " +
    "конфликт и закоммитьте или проверьте, что origin/long/5-big существует; затем повторите команду"

fun makeHandlerMerge(): BranchAction.MergeInto {
    return BranchAction.MergeInto(branch = START_HANDLER_BRANCH, ref = MERGE_HANDLER_REF)
}

fun makeHandlerBranchCreate(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(branch = START_HANDLER_BRANCH, base = START_HANDLER_BASE)
}

fun makeHandlerCopyBranchCreate(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(
        branch = START_HANDLER_BRANCH,
        base = START_HANDLER_BASE,
        copy = START_HANDLER_COPY,
    )
}

fun makeHandlerBranchSwitch(): BranchAction.SwitchBranch {
    return BranchAction.SwitchBranch(branch = START_HANDLER_BRANCH)
}

fun makeHandlerFastForward(): BranchAction.FastForward {
    return BranchAction.FastForward(branch = START_HANDLER_BRANCH)
}

fun makeHandlerCopyFastForward(): BranchAction.FastForward {
    return BranchAction.FastForward(branch = START_HANDLER_BRANCH, copy = START_HANDLER_COPY)
}

fun makeHandlerCopyAdd(): BranchAction.AddCopy {
    return BranchAction.AddCopy(copy = START_HANDLER_COPY, branch = START_HANDLER_BRANCH)
}

fun makeHandlerCopySwitch(): BranchAction.SwitchCopy {
    return BranchAction.SwitchCopy(copy = START_HANDLER_COPY, branch = START_HANDLER_BRANCH)
}

fun makeHandlerBaseSet(): BranchAction.SetBase {
    return BranchAction.SetBase(branch = START_HANDLER_BRANCH, base = START_HANDLER_LONG)
}

fun makeHandlerBranchDelete(): BranchAction.DeleteBranch {
    return BranchAction.DeleteBranch(branch = START_HANDLER_BRANCH)
}

fun makeHandlerRemoteDelete(): BranchAction.DeleteRemoteBranch {
    return BranchAction.DeleteRemoteBranch(branch = START_HANDLER_LONG)
}

fun makeHandlerCopyRemove(): BranchAction.RemoveCopy {
    return BranchAction.RemoveCopy(copy = START_HANDLER_COPY)
}
