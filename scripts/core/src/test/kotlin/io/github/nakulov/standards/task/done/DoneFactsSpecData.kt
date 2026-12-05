package io.github.nakulov.standards.task.done

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.Status

const val DONE_ISSUE = 13
const val DONE_ROOT = "/repo"
const val DONE_COMMON_DIR = "/repo/.git"
const val DONE_TASK_BRANCH = "task/13-task-scripts"
const val DONE_TASK_SLUG = "task-scripts"
const val DONE_TASK_COPY = "/repo/.worktrees/task-scripts"
const val DONE_BLOCK_BRANCH = "task/13-big-pr1"
const val DONE_BLOCK_COPY = "/repo/.worktrees/big-pr1"
const val DONE_FINAL_BRANCH = "task/13-final"
const val DONE_FINAL_SLUG = "final"
const val DONE_LONG_BRANCH = "long/13-big"
const val DONE_LONG_SLUG = "big"
const val DONE_LONG_COPY = "/repo/.worktrees/big"
const val DONE_CHANGED_FILE = "README.md"
const val DONE_NOT_TASK_TEXT = "dev — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…"
const val DONE_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val DONE_NO_PULL_REQUEST_TEXT = "у ветки task/13-task-scripts нет PR — сначала task pr"
const val DONE_NOT_MERGED_TEXT = "PR #31 не слит — сначала слияние"
const val DONE_LONG_OPENED_TEXT = "ветка long/13-big открыта в /repo/.worktrees/big — переключите там ветку и " +
    "повторите task done"
const val DONE_STILL_OPEN_NOTE = "#13 открыта — не последний PR задачи, статус остаётся"
const val DONE_ALREADY_NOTE = "#13 → Done"
const val DONE_NO_LONG_NOTE = "long-ветки задачи #13 нет — удалена только ветка итогового PR"

fun makeDevDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_ROOT,
        branch = "dev",
        isWorktree = false,
    )
}

fun makeTaskDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_ROOT,
        branch = DONE_TASK_BRANCH,
        isWorktree = false,
    )
}

fun makeTaskCopyDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_TASK_COPY,
        branch = DONE_TASK_BRANCH,
        isWorktree = true,
    )
}

fun makeFinalDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_ROOT,
        branch = DONE_FINAL_BRANCH,
        isWorktree = false,
    )
}

fun makeFinalCopyDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_LONG_COPY,
        branch = DONE_FINAL_BRANCH,
        isWorktree = true,
    )
}

fun makeMergedDonePullRequest(): PullRequestFacts {
    return PullRequestFacts(
        number = 30,
        isMerged = true,
        isClosingIssue = true,
    )
}

fun makeClosedDoneTask(): TaskFacts {
    return makeDoneTask(isOpen = false, status = Status.IN_PROGRESS)
}

fun makeOpenDoneTask(): TaskFacts {
    return makeDoneTask(isOpen = true, status = Status.IN_PROGRESS)
}

fun makeLongDoneBranch(): BranchFacts {
    return BranchFacts(
        name = DONE_LONG_BRANCH,
        hasLocal = true,
        hasRemote = true,
    )
}

fun makeOwnDoneCopy(): WorktreeCopy {
    return makeDoneCopy(DONE_TASK_COPY)
}

fun makeLongDoneCopy(): WorktreeCopy {
    return makeDoneCopy(DONE_LONG_COPY)
}

fun makeDevDoneFacts(): DoneFacts {
    return DoneFacts(workspace = makeDevDoneWorkspace())
}

fun makeDirtyDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeDirtyDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
    )
}

fun makeNoPullRequestDoneFacts(): DoneFacts {
    return DoneFacts(workspace = makeTaskDoneWorkspace(), task = makeClosedDoneTask())
}

fun makeNotMergedDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeTaskDoneWorkspace(),
        pullRequest = makeOpenDonePullRequest(),
        task = makeOpenDoneTask(),
    )
}

fun makeLongOpenedDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        longBranch = makeOpenedLongDoneBranch(),
    )
}

fun makeLastDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeTaskDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
    )
}

fun makePartOfCopyDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeTaskCopyDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeOpenDoneTask(),
        copy = makeOwnDoneCopy(),
    )
}

fun makeAlreadyDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeTaskDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeAlreadyDoneTask(),
    )
}

fun makeBlockCopyDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeBlockCopyDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeOpenDoneTask(),
        copy = makeAbsentDoneCopy(DONE_BLOCK_COPY),
    )
}

fun makeFinalCopyDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalCopyDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        longBranch = makeLongDoneBranch(),
        copy = makeLongDoneCopy(),
    )
}

fun makeRemoteLongDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        longBranch = makeRemoteOnlyLongDoneBranch(),
    )
}

fun makeLocalLongDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        longBranch = makeLocalOnlyLongDoneBranch(),
    )
}

fun makeFinalNoLongDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeAlreadyDoneTask(),
    )
}

fun makeFinalMainDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        longBranch = makeLongDoneBranch(),
    )
}

fun makeFinalCopyNoLongDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalCopyDoneWorkspace(),
        isFinal = true,
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
        copy = makeLongDoneCopy(),
    )
}

fun makeLongBranchDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_ROOT,
        branch = DONE_LONG_BRANCH,
        isWorktree = false,
    )
}

fun makeLongBranchDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeLongBranchDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeClosedDoneTask(),
    )
}

fun makeDirtyNotMergedDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeDirtyDoneWorkspace(),
        pullRequest = makeOpenDonePullRequest(),
        task = makeOpenDoneTask(),
    )
}

fun makeDirtyNoPullRequestDoneFacts(): DoneFacts {
    return DoneFacts(workspace = makeDirtyDoneWorkspace(), task = makeClosedDoneTask())
}

fun makeLongOpenedNotMergedDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeFinalDoneWorkspace(),
        isFinal = true,
        pullRequest = makeOpenDonePullRequest(),
        task = makeOpenDoneTask(),
        longBranch = makeOpenedLongDoneBranch(),
    )
}

fun makeOpenDoneStatusDoneFacts(): DoneFacts {
    return DoneFacts(
        workspace = makeTaskDoneWorkspace(),
        pullRequest = makeMergedDonePullRequest(),
        task = makeDoneTask(isOpen = true, status = Status.DONE),
    )
}

fun makeOpenDoneStatusDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(BranchAction.UpdateDev, BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH)),
        notes = listOf(DONE_STILL_OPEN_NOTE),
    )
}

fun makeDoneRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

fun makeLastDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.UpdateDev,
            BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH),
            GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
        ),
    )
}

fun makePartOfCopyDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.DetachCopy,
            BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH),
            BranchAction.RemoveCopy(copy = DONE_TASK_COPY),
        ),
        notes = listOf(DONE_STILL_OPEN_NOTE),
    )
}

fun makeAlreadyDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(BranchAction.UpdateDev, BranchAction.DeleteBranch(branch = DONE_TASK_BRANCH)),
        notes = listOf(DONE_ALREADY_NOTE),
    )
}

fun makeBlockCopyDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(BranchAction.DetachCopy, BranchAction.DeleteBranch(branch = DONE_BLOCK_BRANCH)),
        notes = listOf(DONE_STILL_OPEN_NOTE),
    )
}

fun makeFinalCopyDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.DetachCopy,
            BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
            BranchAction.DeleteBranch(branch = DONE_LONG_BRANCH),
            BranchAction.DeleteRemoteBranch(branch = DONE_LONG_BRANCH),
            GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
            BranchAction.RemoveCopy(copy = DONE_LONG_COPY),
        ),
    )
}

fun makeRemoteLongDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.UpdateDev,
            BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
            BranchAction.DeleteRemoteBranch(branch = DONE_LONG_BRANCH),
            GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
        ),
    )
}

fun makeLocalLongDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.UpdateDev,
            BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH),
            BranchAction.DeleteBranch(branch = DONE_LONG_BRANCH),
            GitHubAction.MoveCard(issue = DONE_ISSUE, status = Status.DONE),
        ),
    )
}

fun makeFinalNoLongDoneDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(BranchAction.UpdateDev, BranchAction.DeleteBranch(branch = DONE_FINAL_BRANCH)),
        notes = listOf(DONE_NO_LONG_NOTE, DONE_ALREADY_NOTE),
    )
}

private fun makeDoneWorkspace(
    root: String,
    branch: String,
    isWorktree: Boolean,
): Workspace {
    return Workspace(
        root = root,
        mainRoot = DONE_ROOT,
        commonDir = DONE_COMMON_DIR,
        isWorktree = isWorktree,
        isClean = true,
        changes = emptyList(),
        currentBranch = branch,
        worktrees = listOf(element = DONE_ROOT),
    )
}

private fun makeDirtyDoneWorkspace(): Workspace {
    return Workspace(
        root = DONE_ROOT,
        mainRoot = DONE_ROOT,
        commonDir = DONE_COMMON_DIR,
        isWorktree = false,
        isClean = false,
        changes = listOf(element = DONE_CHANGED_FILE),
        currentBranch = DONE_TASK_BRANCH,
        worktrees = listOf(element = DONE_ROOT),
    )
}

private fun makeBlockCopyDoneWorkspace(): Workspace {
    return makeDoneWorkspace(
        root = DONE_LONG_COPY,
        branch = DONE_BLOCK_BRANCH,
        isWorktree = true,
    )
}

private fun makeOpenDonePullRequest(): PullRequestFacts {
    return PullRequestFacts(
        number = 31,
        isMerged = false,
        isClosingIssue = true,
    )
}

private fun makeAlreadyDoneTask(): TaskFacts {
    return makeDoneTask(isOpen = false, status = Status.DONE)
}

private fun makeDoneTask(isOpen: Boolean, status: Status): TaskFacts {
    return TaskFacts(
        number = DONE_ISSUE,
        isOpen = isOpen,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = status,
    )
}

// Long-ветка открыта в своей копии, а task done запущен из ветки final в основной папке.
private fun makeOpenedLongDoneBranch(): BranchFacts {
    return BranchFacts(
        name = DONE_LONG_BRANCH,
        hasLocal = true,
        hasRemote = true,
        openedAt = DONE_LONG_COPY,
    )
}

// Повтор task done: в origin long-ветку уже удалили, локальная осталась — или наоборот.
private fun makeRemoteOnlyLongDoneBranch(): BranchFacts {
    return BranchFacts(
        name = DONE_LONG_BRANCH,
        hasLocal = false,
        hasRemote = true,
    )
}

private fun makeLocalOnlyLongDoneBranch(): BranchFacts {
    return BranchFacts(
        name = DONE_LONG_BRANCH,
        hasLocal = true,
        hasRemote = false,
    )
}

private fun makeDoneCopy(path: String): WorktreeCopy {
    return WorktreeCopy(
        path = path,
        isPresent = true,
        isRegistered = true,
        hasChanges = false,
    )
}

// Ветка блока слита в копии long-ветки: своей копии .worktrees/<slug блока> нет.
private fun makeAbsentDoneCopy(path: String): WorktreeCopy {
    return WorktreeCopy(
        path = path,
        isPresent = false,
        isRegistered = false,
        hasChanges = false,
    )
}
