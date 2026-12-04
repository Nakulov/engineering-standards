package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.RepositorySettingsFacts

const val SETUP_FACTS_SETTINGS = "{\"id\":1296269,\"allow_squash_merge\":true,\"allow_merge_commit\":false," +
    "\"allow_rebase_merge\":false,\"squash_merge_commit_title\":\"PR_TITLE\"," +
    "\"squash_merge_commit_message\":\"COMMIT_MESSAGES\",\"delete_branch_on_merge\":true," +
    "\"allow_update_branch\":true,\"allow_auto_merge\":false,\"has_issues\":true,\"has_projects\":true," +
    "\"has_wiki\":true,\"has_discussions\":false}"
const val SETUP_FACTS_WITHOUT_ADMIN = "{\"id\":1296269,\"has_issues\":true,\"has_projects\":true," +
    "\"has_wiki\":false,\"has_discussions\":false}"
const val SETUP_FACTS_BROKEN = "{\"has_wiki\":\"maybe\"}"

fun makeCommitMessagesSettingsFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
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
}

fun makeWithoutAdminSettingsFacts(): RepositorySettingsFacts {
    return RepositorySettingsFacts(
        hasIssues = true,
        hasProjects = true,
        hasWiki = false,
        hasDiscussions = false,
    )
}
