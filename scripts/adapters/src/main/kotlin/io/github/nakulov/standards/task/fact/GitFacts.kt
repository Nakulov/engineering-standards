package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.GitFactSource
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitTags
import io.github.nakulov.standards.task.release.ReleaseHistory
import jakarta.inject.Inject

private const val ORIGIN = "origin/"

/** Факты git: рабочая папка, ветка и копия задачи. */
// Семь зависимостей: фасад фактов git собирает все источники, разбивать его по смыслу нельзя.
@Suppress("LongParameterList")
class GitFacts
@Inject constructor(
    private val repository: GitRepository,
    private val commits: GitCommits,
    private val worktree: WorktreeFacts,
    private val remote: GitRemote,
    private val branches: GitBranches,
    private val branchBase: GitBranchBase,
    private val tags: GitTags,
) : GitFactSource {

    override fun getWorkspace(): Workspace {
        val changes = commits.changedPaths()
        return Workspace(
            root = repository.root(),
            mainRoot = repository.mainRoot(),
            commonDir = repository.commonDir(),
            isWorktree = repository.isWorktree(),
            isClean = changes.isEmpty(),
            changes = changes,
            currentBranch = repository.currentBranch(),
            worktrees = worktree.getWorktrees(),
        )
    }

    override fun getBranch(name: String): BranchFacts {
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
            openedAt = worktree.findOpenedAt(name),
        )
    }

    override fun findLongBranch(issue: Int): BranchFacts? {
        val name = branches.longBranch(issue) ?: return null
        return getBranch(name)
    }

    override fun getCopy(slug: String): WorktreeCopy {
        return worktree.getCopy(slug)
    }

    override fun getIncludedFiles(): IncludedFiles {
        return worktree.getIncludedFiles()
    }

    override fun getAddedPaths(base: String): List<String> {
        return repository.addedPaths(base)
    }

    override fun getBranchAddedPaths(branch: String, base: String): List<String> {
        return repository.addedPathsIn(branch, base)
    }

    override fun getReleaseHistory(): ReleaseHistory {
        tags.fetch()
        val lastTag = tags.findLastTag(BranchAction.DEV_BASE)
        val commit = tags.resolveCommit(BranchAction.DEV_BASE)
        return ReleaseHistory(
            commit = commit,
            commits = tags.findCommitsSince(lastTag, BranchAction.DEV_BASE),
            hasWorkflow = tags.hasFile(commit, ReleaseHistory.WORKFLOW_PATH),
            lastTag = lastTag,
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
