package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.RepositorySetupFactSource
import io.github.nakulov.standards.setup.RepositorySettingsFacts
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.RepositorySettingsResponse
import jakarta.inject.Inject

/**
 * Факты шагов `setup` над репозиторием GitHub: `gh api` с разбором по DTO. Ошибки `gh` и ответ не по DTO идут дальше
 * без обёртки, как в [RepositoryBranchFacts].
 */
class RepositorySetupFacts
@Inject constructor(
    private val gitHub: GitHub,
) : RepositorySetupFactSource {

    override fun getRepositorySettings(): RepositorySettingsFacts {
        val response = GitHubJson.decode(RepositorySettingsResponse.serializer(), gitHub.read(listOf(API, REPOSITORY)))
        return RepositorySettingsFacts(
            canSquashMerge = response.canSquashMerge,
            canMergeCommit = response.canMergeCommit,
            canRebaseMerge = response.canRebaseMerge,
            squashMergeCommitTitle = response.squashMergeCommitTitle,
            squashMergeCommitMessage = response.squashMergeCommitMessage,
            shouldDeleteBranchOnMerge = response.shouldDeleteBranchOnMerge,
            canUpdateBranch = response.canUpdateBranch,
            canAutoMerge = response.canAutoMerge,
            hasIssues = response.hasIssues,
            hasProjects = response.hasProjects,
            hasWiki = response.hasWiki,
            hasDiscussions = response.hasDiscussions,
        )
    }
}
