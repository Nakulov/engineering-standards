package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Ответ `gh api repos/{owner}/{repo}`: настройки, которые сверяет стандарт. Поля слияния GitHub присылает только
 * администратору — без прав они `null`.
 */
@Serializable
data class RepositorySettingsResponse(
    @SerialName("allow_squash_merge")
    val canSquashMerge: Boolean? = null,
    @SerialName("allow_merge_commit")
    val canMergeCommit: Boolean? = null,
    @SerialName("allow_rebase_merge")
    val canRebaseMerge: Boolean? = null,
    @SerialName("squash_merge_commit_title")
    val squashMergeCommitTitle: String? = null,
    @SerialName("squash_merge_commit_message")
    val squashMergeCommitMessage: String? = null,
    @SerialName("delete_branch_on_merge")
    val shouldDeleteBranchOnMerge: Boolean? = null,
    @SerialName("allow_update_branch")
    val canUpdateBranch: Boolean? = null,
    @SerialName("allow_auto_merge")
    val canAutoMerge: Boolean? = null,
    @SerialName("has_issues")
    val hasIssues: Boolean? = null,
    @SerialName("has_projects")
    val hasProjects: Boolean? = null,
    @SerialName("has_wiki")
    val hasWiki: Boolean? = null,
    @SerialName("has_discussions")
    val hasDiscussions: Boolean? = null,
)
