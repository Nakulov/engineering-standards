package io.github.nakulov.standards.task.graph

import dagger.Module
import dagger.Provides
import io.github.nakulov.standards.task.git.Git
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees

/** Фасад `Git` из `:scripts` над частями `:adapters`, пока прежние команды не переведены на факты и действия. */
@Module
object LegacyGitModule {

    @Provides
    fun provideGit(
        repository: GitRepository,
        branches: GitBranches,
        branchBase: GitBranchBase,
        remote: GitRemote,
        commits: GitCommits,
        worktrees: GitWorktrees,
    ): Git {
        return Git(
            repository = repository,
            branches = branches,
            branchBase = branchBase,
            remote = remote,
            commits = commits,
            worktrees = worktrees,
        )
    }
}
