package io.github.nakulov.standards.task.git

const val MAIN_ROOT = "/repo"
const val TASK_COPY = "/repo/.worktrees/x"
const val TASK_BRANCH = "task/1-x"
const val TASK_HEAD = "def456"
const val PLAN_COPY = "/tmp/plan"
const val LONG_BRANCH = "long/7-big"
const val INCLUDE_COPY = "/copy"
const val INCLUDE_LIST_FILE = "/repo/.worktreeinclude"
const val INCLUDED_FILE = "local.properties"
const val IGNORED_FILE = "build/out.txt"

// Две копии: основная на dev, .worktrees/x на task/1-x.
const val WORKTREE_LIST = "worktree /repo\nHEAD abc\nbranch refs/heads/dev\n\n" +
    "worktree /repo/.worktrees/x\nHEAD def\nbranch refs/heads/task/1-x"

fun makeWorktreeListArgs(): List<String> {
    return listOf("worktree", "list", "--porcelain")
}

fun makeSwitchArgs(): List<String> {
    return listOf("switch", "--quiet", LONG_BRANCH)
}

fun makeIgnoredByListArgs(): List<String> {
    return listOf("ls-files", "--others", "--ignored", "--exclude-from=/repo/.worktreeinclude")
}
