package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.SettingChange

const val SETTINGS_AREA = "настройки"

fun makeStandardSettingsFacts(): RepositorySettingsFacts {
    return makeSettingsFacts(
        title = "PR_TITLE",
        message = "PR_BODY",
        hasWiki = false,
    )
}

fun makeSquashMessageWikiFacts(): RepositorySettingsFacts {
    return makeSettingsFacts(
        title = "PR_TITLE",
        message = "COMMIT_MESSAGES",
        hasWiki = true,
    )
}

fun makeSquashTitleFacts(): RepositorySettingsFacts {
    return makeSettingsFacts(
        title = "COMMIT_OR_PR_TITLE",
        message = "PR_BODY",
        hasWiki = false,
    )
}

fun makeNoWikiFieldFacts(): RepositorySettingsFacts {
    return makeSettingsFacts(
        title = "PR_TITLE",
        message = "PR_BODY",
        hasWiki = null,
    )
}

fun makeSquashPairFacts(): RepositorySettingsFacts {
    return makeSettingsFacts(
        title = "COMMIT_OR_PR_TITLE",
        message = "COMMIT_MESSAGES",
        hasWiki = false,
    )
}

fun makeNoSquashMergeFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = false,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeMergeCommitFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = true,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeRebaseMergeFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = true,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeKeepBranchFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = false,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeNoUpdateBranchFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = false,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeAutoMergeFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = true,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeNoIssuesFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = false,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeNoProjectsFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = false,
        hasWiki = false,
        hasDiscussions = false,
    )
}

fun makeDiscussionsFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = "PR_TITLE",
        squashMergeCommitMessage = "PR_BODY",
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = true,
    )
}

fun makeSettingsOkResult(): StepResult {
    return StepResult(
        area = SETTINGS_AREA,
        actions = emptyList(),
        messages = emptyList(),
    )
}

fun makeSquashMessageWikiResult(): StepResult {
    return makeSettingsUpdateResult(
        changes = listOf(
            SettingChange(
                name = "squash_merge_commit_title",
                from = "PR_TITLE",
                to = "PR_TITLE",
            ),
            SettingChange(
                name = "squash_merge_commit_message",
                from = "COMMIT_MESSAGES",
                to = "PR_BODY",
            ),
            SettingChange(
                name = "has_wiki",
                from = "true",
                to = "false",
            ),
        ),
    )
}

fun makeSquashTitleResult(): StepResult {
    return makeSettingsUpdateResult(
        changes = listOf(
            SettingChange(
                name = "squash_merge_commit_title",
                from = "COMMIT_OR_PR_TITLE",
                to = "PR_TITLE",
            ),
            SettingChange(
                name = "squash_merge_commit_message",
                from = "PR_BODY",
                to = "PR_BODY",
            ),
        ),
    )
}

fun makeSquashPairResult(): StepResult {
    return makeSettingsUpdateResult(
        changes = listOf(
            SettingChange(
                name = "squash_merge_commit_title",
                from = "COMMIT_OR_PR_TITLE",
                to = "PR_TITLE",
            ),
            SettingChange(
                name = "squash_merge_commit_message",
                from = "COMMIT_MESSAGES",
                to = "PR_BODY",
            ),
        ),
    )
}

fun makeSingleSettingResult(
    name: String,
    from: String,
    to: String,
): StepResult {
    return makeSettingsUpdateResult(
        changes = listOf(
            SettingChange(
                name = name,
                from = from,
                to = to,
            ),
        ),
    )
}

fun makeNoWikiFieldResult(): StepResult {
    return makeSettingsUpdateResult(
        changes = listOf(
            SettingChange(
                name = "has_wiki",
                from = "null",
                to = "false",
            ),
        ),
    )
}

private fun makeSettingsFacts(
    title: String,
    message: String,
    hasWiki: Boolean?,
): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        canSquashMerge = true,
        canMergeCommit = false,
        canRebaseMerge = false,
        squashMergeCommitTitle = title,
        squashMergeCommitMessage = message,
        shouldDeleteBranchOnMerge = true,
        canUpdateBranch = true,
        canAutoMerge = false,
        hasIssues = true,
        hasProjects = true,
        hasWiki = hasWiki,
        hasDiscussions = false,
    )
}

private fun makeSettingsUpdateResult(changes: List<SettingChange>): StepResult {
    return StepResult(
        area = SETTINGS_AREA,
        actions = listOf(RepositorySetupAction.UpdateRepositorySettings(changes = changes)),
        messages = emptyList(),
    )
}
