package io.github.nakulov.standards.task.git

import jakarta.inject.Inject

/**
 * Операции `git` для команд и setup `:scripts`: фасад частей из `:adapters` с прежними методами — команды не меняются,
 * пока их не переведут на факты и действия. Уходит вместе с `:scripts`.
 */
class Git
@Inject constructor(
    private val repository: GitRepository,
    private val branches: GitBranches,
    private val branchBase: GitBranchBase,
    private val remote: GitRemote,
    private val commits: GitCommits,
    private val worktrees: GitWorktrees,
) {

    fun isWorktree(): Boolean = repository.isWorktree()

    fun isClean(): Boolean = repository.isClean()

    fun root(): String = repository.root()

    fun currentBranch(): String = repository.currentBranch()

    fun fetch() {
        remote.fetch()
    }

    fun hasLocalBranch(name: String): Boolean = branches.hasLocalBranch(name)

    fun hasRemoteBranch(name: String): Boolean = branches.hasRemoteBranch(name)

    fun createBranch(name: String, base: String) {
        branches.createBranch(name, base)
    }

    fun switchTo(name: String) {
        branches.switchTo(name)
    }

    fun fastForward(name: String) {
        remote.fastForward(name)
    }

    fun detach(ref: String) {
        branches.detach(ref)
    }

    fun updateDev() {
        branches.updateDev()
    }

    fun deleteBranch(name: String) {
        branches.deleteBranch(name)
    }

    fun push(name: String) {
        remote.push(name)
    }

    fun setBase(branch: String, base: String) {
        branchBase.setBase(branch, base)
    }

    fun base(branch: String): String? = branchBase.base(branch)

    fun longBranch(issue: Int): String? = branches.longBranch(issue)

    fun merge(ref: String): Boolean = branches.merge(ref)

    fun deleteRemoteBranch(name: String) {
        remote.deleteRemoteBranch(name)
    }

    fun hasCommits(): Boolean = repository.hasCommits()

    fun firstCommit(
        branch: String,
        message: String,
        paths: List<String>,
    ) {
        commits.firstCommit(
            branch,
            message,
            paths,
        )
    }

    fun changedPaths(): List<String> = commits.changedPaths()

    fun commitPaths(paths: List<String>, messageFile: String) {
        commits.commitPaths(paths, messageFile)
    }

    fun commonDir(): String = repository.commonDir()

    fun mainRoot(): String = repository.mainRoot()

    fun addedPaths(base: String): List<String> = repository.addedPaths(base)

    fun trackedPaths(pattern: String): List<String> = repository.trackedPaths(pattern)

    fun removeAndCommit(paths: List<String>, message: String) {
        commits.removeAndCommit(paths, message)
    }

    fun openedAt(branch: String): String? = worktrees.openedAt(branch)

    fun isAncestor(ancestor: String, descendant: String): Boolean = branchBase.isAncestor(ancestor, descendant)

    fun addWorktree(path: String, ref: String) {
        worktrees.addWorktree(path, ref)
    }

    fun removeWorktree(path: String) {
        worktrees.removeWorktree(path)
    }

    fun addBranchWorktree(
        path: String,
        name: String,
        base: String,
    ) {
        worktrees.addBranchWorktree(
            path,
            name,
            base,
        )
    }

    fun addWorktreeOn(path: String, name: String) {
        worktrees.addWorktreeOn(path, name)
    }

    fun fastForwardIn(path: String, name: String) {
        remote.fastForwardIn(path, name)
    }

    fun copyPath(slug: String): String = worktrees.copyPath(slug)

    fun includedPaths(path: String, listFile: String): List<String> = worktrees.includedPaths(path, listFile)

    fun worktrees(): List<String> = worktrees.worktrees()

    fun switchIn(path: String, name: String) {
        worktrees.switchIn(path, name)
    }

    fun hasChanges(path: String): Boolean = commits.hasChanges(path)

    fun commitAll(path: String, message: String) {
        commits.commitAll(path, message)
    }

    fun pushHead(path: String, branch: String) {
        remote.pushHead(path, branch)
    }

    fun head(path: String): String = worktrees.head(path)

    fun moveBranch(branch: String, commit: String) {
        branches.moveBranch(branch, commit)
    }
}
