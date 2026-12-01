package io.github.nakulov.standards.task.git

// Две копии: основная на dev, .worktrees/x на task/1-x.
const val WORKTREE_LIST = "worktree /repo\nHEAD abc\nbranch refs/heads/dev\n\n" +
    "worktree /repo/.worktrees/x\nHEAD def\nbranch refs/heads/task/1-x"
