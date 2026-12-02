package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees

private const val ORIGIN = "origin/"

/**
 * Факты git для сборщика фактов: рабочая папка и ветка. Отдельно от фактов `gh` — у сборщика иначе девять
 * адаптеров в конструкторе.
 */
class GitFacts(
    private val repository: GitRepository,
    private val commits: GitCommits,
    private val worktrees: GitWorktrees,
    private val remote: GitRemote,
    private val branches: GitBranches,
    private val branchBase: GitBranchBase,
) {

    fun getWorkspace(): Workspace {
        val changes = commits.changedPaths()
        return Workspace(
            root = repository.root(),
            mainRoot = repository.mainRoot(),
            commonDir = repository.commonDir(),
            isWorktree = repository.isWorktree(),
            isClean = changes.isEmpty(),
            changes = changes,
            currentBranch = repository.currentBranch(),
            worktrees = worktrees.worktrees(),
        )
    }

    /** `git fetch` — до чтения веток: положение считается по свежему origin. */
    fun getBranch(name: String): BranchFacts {
        remote.fetch()
        val hasLocal = branches.hasLocalBranch(name)
        val hasRemote = branches.hasRemoteBranch(name)
        val sync = if (hasLocal && hasRemote) findSync(name) else null
        return BranchFacts(
            name = name,
            hasLocal = hasLocal,
            hasRemote = hasRemote,
            sync = sync,
            base = branchBase.base(name),
            openedAt = worktrees.openedAt(name),
        )
    }

    private fun findSync(name: String): Sync {
        val remoteName = "$ORIGIN$name"
        val isRemoteAncestor = branchBase.isAncestor(ancestor = remoteName, descendant = name)
        val isLocalAncestor = branchBase.isAncestor(ancestor = name, descendant = remoteName)
        return when {
            isRemoteAncestor && isLocalAncestor -> Sync.SAME
            isRemoteAncestor -> Sync.AHEAD
            isLocalAncestor -> Sync.BEHIND
            else -> Sync.DIVERGED
        }
    }
}
