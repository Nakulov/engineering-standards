package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RepositorySettingsResponseSpec : BehaviorSpec({
    val response = RepositorySettingsResponse(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "COMMIT_MESSAGES",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = true,
        hasDiscussions = false,
    )

    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/repository_settings.json", expected = response)
        shouldEncodeTest(value = response, resource = "dto/github/repository_settings.json")
        shouldDecodeTest(
            resource = "dto/github/repository_settings_without_admin.json",
            expected = RepositorySettingsResponse(
                hasIssues = true,
                hasProjects = true,
                hasWiki = false,
                hasDiscussions = false,
            ),
        )
    }
})
