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
