package io.github.nakulov.standards.task.commit

import io.github.nakulov.standards.fact.Workspace

const val COMMIT_MESSAGE_PATH = "/work/message.txt"
const val COMMIT_ADDED_BASE = "origin/dev"
const val COMMIT_PLAN_PATH = "plans/commit-commands.md"
const val COMMIT_ROOT = "/work"

fun makeCommitRequest(): CommitRequest {
    return CommitRequest(messagePath = COMMIT_MESSAGE_PATH)
}

fun makeCommitAddedPaths(): List<String> {
    return listOf(COMMIT_PLAN_PATH, COMMIT_FIRST_FILE)
}

fun makeCommitChanges(): List<String> {
    return listOf(COMMIT_FIRST_FILE, COMMIT_SECOND_FILE)
}

fun makeCommitWorkspace(): Workspace {
    return Workspace(
        root = COMMIT_ROOT,
        mainRoot = COMMIT_ROOT,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = false,
        changes = makeCommitChanges(),
        currentBranch = "task/209-new-commit-core",
        worktrees = listOf(element = COMMIT_ROOT),
    )
}

fun makeCollectedCommitFacts(): CommitFacts {
    return CommitFacts(
        changes = makeCommitChanges(),
        addedPaths = makeCommitAddedPaths(),
        message = COMMIT_TEXT,
    )
}

fun makeNoMessageCommitFacts(): CommitFacts {
    return CommitFacts()
}
