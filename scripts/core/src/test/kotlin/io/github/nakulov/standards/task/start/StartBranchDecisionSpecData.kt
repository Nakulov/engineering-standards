package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.task.git.BranchName

const val START_FROM = "long/5-big"
const val START_FROM_BASE = "origin/long/5-big"
const val START_LONG_BRANCH = "long/13-task-scripts"
const val START_OTHER_FOLDER = "/repo-other"
const val START_INCLUDED_FILE = "local.properties"
const val START_MISSING_LINE = "keys.txt"
const val START_OPENED_TEXT = "ветка task/13-task-scripts открыта в /repo-other — работайте там"
const val START_OPENED_MAIN_TEXT = "ветка task/13-task-scripts открыта в /repo — работайте там"
const val START_DIVERGED_TEXT = "локальная task/13-task-scripts расходится с origin/task/13-task-scripts — " +
    "сведите вручную"
const val START_NO_FROM_TEXT = "нет ветки origin/long/5-big — сначала task start <N> <slug> --long"
const val START_OCCUPIED_TEXT = "папка /repo/.worktrees/task-scripts занята — работайте там или удалите её"
const val START_COPY_EXISTS_NOTE = "копия уже есть: /repo/.worktrees/task-scripts"
const val START_MISSING_NOTE = ".worktreeinclude: keys.txt — нет в основной папке, пропущено"

fun makeLongStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = true,
        ),
        isWorktree = false,
    )
}

fun makeFromStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = false,
        from = START_FROM,
    )
}

fun makeLongCopyStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = true,
        ),
        isWorktree = true,
    )
}

fun makeFromCopyStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = true,
        from = START_FROM,
    )
}

fun makePushedFromBranch(): BranchFacts {
    return BranchFacts(
        name = START_FROM,
        hasLocal = false,
        hasRemote = true,
    )
}

fun makeOwnStartCopy(): WorktreeCopy {
    return makeStartCopy(isRegistered = true, hasChanges = false)
}

fun makeForeignStartCopy(): WorktreeCopy {
    return makeStartCopy(isRegistered = false, hasChanges = false)
}

fun makeChangedStartCopy(): WorktreeCopy {
    return makeStartCopy(isRegistered = true, hasChanges = true)
}

// Ветка здесь: открыта в другой папке.
fun makeOpenedElsewhereFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_OTHER_FOLDER))
}

fun makeDivergedFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.DIVERGED, openedAt = null))
}

fun makeAbsentFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeAbsentStartBranch())
}

fun makeBehindFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = null))
}

fun makeRemoteOnlyFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeRemoteOnlyStartBranch())
}

// Ветка уже открыта в этой папке — повторный запуск.
fun makeOpenedMainFacts(): StartFacts {
    return makeHereBranchFacts(branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_ROOT))
}

fun makeAbsentLongFacts(): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = BranchFacts(
            name = START_LONG_BRANCH,
            hasLocal = false,
            hasRemote = false,
        ),
    )
}

fun makePushedFromFacts(): StartFacts {
    return makeFromBranchFacts(fromBranch = makePushedFromBranch())
}

fun makeMissingFromFacts(): StartFacts {
    return makeFromBranchFacts(fromBranch = makeMissingFromBranch())
}

// Ветка в копии: открыта в своей копии и отстала от origin — повторный запуск после слияния PR блока.
fun makeOpenedCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = START_COPY),
        copy = makeOwnStartCopy(),
        included = makeNoStartIncluded(),
    )
}

// Ветка в копии: открыта в своей копии и не отстала — повторный запуск без новых коммитов.
fun makeOpenedSameCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_COPY),
        copy = makeOwnStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeOpenedMainCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeExistingStartBranch(sync = Sync.SAME, openedAt = START_ROOT),
        copy = makeAbsentStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeDivergedCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeExistingStartBranch(sync = Sync.DIVERGED, openedAt = null),
        copy = makeAbsentStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeRemoteOnlyCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeRemoteOnlyStartBranch(),
        copy = makeAbsentStartCopy(),
        included = makeListedStartIncluded(),
    )
}

fun makeBehindOwnCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeExistingStartBranch(sync = Sync.BEHIND, openedAt = null),
        copy = makeOwnStartCopy(),
        included = makeListedStartIncluded(),
    )
}

fun makeForeignCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeRemoteOnlyStartBranch(),
        copy = makeForeignStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeChangedCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeRemoteOnlyStartBranch(),
        copy = makeChangedStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeOccupiedNewCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeAbsentStartBranch(),
        copy = makeForeignStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeNewCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeAbsentStartBranch(),
        copy = makeAbsentStartCopy(),
        included = makeListedStartIncluded(),
    )
}

fun makeNewEmptyCopyFacts(): StartFacts {
    return makeCopyBranchFacts(
        branch = makeAbsentStartBranch(),
        copy = makeAbsentStartCopy(),
        included = makeNoStartIncluded(),
    )
}

fun makeNewLongCopyFacts(): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = BranchFacts(
            name = START_LONG_BRANCH,
            hasLocal = false,
            hasRemote = false,
        ),
        copy = makeAbsentStartCopy(),
        included = makeListedStartIncluded(),
    )
}

fun makePushedFromCopyFacts(): StartFacts {
    return makeFromCopyBranchFacts(
        branch = makeAbsentStartBranch(),
        fromBranch = makePushedFromBranch(),
        included = makeListedStartIncluded(),
    )
}

fun makeMissingFromCopyFacts(): StartFacts {
    return makeFromCopyBranchFacts(
        branch = makeAbsentStartBranch(),
        fromBranch = makeMissingFromBranch(),
        included = makeNoStartIncluded(),
    )
}

// Ветка уже есть: long-ветка `--from` не нужна, отказа про неё нет.
fun makeExistingFromCopyFacts(): StartFacts {
    return makeFromCopyBranchFacts(
        branch = makeRemoteOnlyStartBranch(),
        fromBranch = makeMissingFromBranch(),
        included = makeNoStartIncluded(),
    )
}

fun makeAbsentBranchDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(BranchAction.CreateBranch(branch = START_BRANCH, base = START_DEV)))
}

fun makeBehindBranchDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.SwitchBranch(branch = START_BRANCH),
            BranchAction.FastForward(branch = START_BRANCH),
        ),
    )
}

fun makeSwitchBranchDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(BranchAction.SwitchBranch(branch = START_BRANCH)))
}

fun makeLongBranchDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(branch = START_LONG_BRANCH, base = START_DEV),
            GitAction.PushBranch(branch = START_LONG_BRANCH),
        ),
    )
}

fun makeFromBranchDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(branch = START_BRANCH, base = START_FROM_BASE),
            BranchAction.SetBase(branch = START_BRANCH, base = START_FROM),
        ),
    )
}

fun makeOpenedCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(BranchAction.FastForward(branch = START_BRANCH, copy = START_COPY)),
        notes = listOf(START_COPY_EXISTS_NOTE),
    )
}

fun makeOpenedSameCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = emptyList(),
        notes = listOf(START_COPY_EXISTS_NOTE),
    )
}

fun makeAddCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.AddCopy(copy = START_COPY, branch = START_BRANCH),
            makeIncludedStartCopy(),
        ),
        notes = listOf(START_MISSING_NOTE),
    )
}

fun makeSwitchCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.SwitchCopy(copy = START_COPY, branch = START_BRANCH),
            BranchAction.FastForward(branch = START_BRANCH, copy = START_COPY),
        ),
    )
}

fun makeNewCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(
                branch = START_BRANCH,
                base = START_DEV,
                copy = START_COPY,
            ),
            makeIncludedStartCopy(),
        ),
        notes = listOf(START_MISSING_NOTE),
    )
}

fun makeNewEmptyCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(
                branch = START_BRANCH,
                base = START_DEV,
                copy = START_COPY,
            ),
        ),
    )
}

fun makeNewLongCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(
                branch = START_LONG_BRANCH,
                base = START_DEV,
                copy = START_COPY,
            ),
            makeIncludedStartCopy(),
            GitAction.PushBranch(branch = START_LONG_BRANCH),
        ),
        notes = listOf(START_MISSING_NOTE),
    )
}

fun makeFromCopyDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(
                branch = START_BRANCH,
                base = START_FROM_BASE,
                copy = START_COPY,
            ),
            BranchAction.SetBase(branch = START_BRANCH, base = START_FROM),
            makeIncludedStartCopy(),
        ),
        notes = listOf(START_MISSING_NOTE),
    )
}

fun makeExistingFromCopyDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(BranchAction.AddCopy(copy = START_COPY, branch = START_BRANCH)))
}

private fun makeMissingFromBranch(): BranchFacts {
    return BranchFacts(
        name = START_FROM,
        hasLocal = false,
        hasRemote = false,
    )
}

private fun makeExistingStartBranch(sync: Sync, openedAt: String?): BranchFacts {
    return BranchFacts(
        name = START_BRANCH,
        hasLocal = true,
        hasRemote = true,
        sync = sync,
        openedAt = openedAt,
    )
}

private fun makeRemoteOnlyStartBranch(): BranchFacts {
    return BranchFacts(
        name = START_BRANCH,
        hasLocal = false,
        hasRemote = true,
    )
}

private fun makeStartCopy(isRegistered: Boolean, hasChanges: Boolean): WorktreeCopy {
    return WorktreeCopy(
        path = START_COPY,
        isPresent = true,
        isRegistered = isRegistered,
        hasChanges = hasChanges,
    )
}

private fun makeListedStartIncluded(): IncludedFiles {
    return IncludedFiles(paths = listOf(START_INCLUDED_FILE), missing = listOf(START_MISSING_LINE))
}

private fun makeIncludedStartCopy(): FileAction.CopyFiles {
    return FileAction.CopyFiles(
        paths = listOf(START_INCLUDED_FILE),
        from = START_ROOT,
        to = START_COPY,
    )
}

private fun makeHereBranchFacts(branch: BranchFacts): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = branch,
    )
}

private fun makeFromBranchFacts(fromBranch: BranchFacts): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = makeAbsentStartBranch(),
        fromBranch = fromBranch,
    )
}

private fun makeCopyBranchFacts(
    branch: BranchFacts,
    copy: WorktreeCopy,
    included: IncludedFiles,
): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = branch,
        copy = copy,
        included = included,
    )
}

private fun makeFromCopyBranchFacts(
    branch: BranchFacts,
    fromBranch: BranchFacts,
    included: IncludedFiles,
): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = branch,
        fromBranch = fromBranch,
        copy = makeAbsentStartCopy(),
        included = included,
    )
}
