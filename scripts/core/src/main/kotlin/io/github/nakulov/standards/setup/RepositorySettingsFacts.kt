package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.SettingChange

private const val AREA = "настройки"
private const val SQUASH_TITLE = "squash_merge_commit_title"
private const val SQUASH_MESSAGE = "squash_merge_commit_message"
private val SQUASH_PAIR = setOf(SQUASH_TITLE, SQUASH_MESSAGE)

// Только squash с заголовком и описанием PR, автоудаление веток, кнопка «Update branch», wiki и discussions
// выключены, auto-merge выключен — сливает человек.
private val STANDARD = RepositorySettingsFacts(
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
    hasDiscussions = false,
)

/**
 * Настройки репозитория GitHub, которые сверяет стандарт. `null` — GitHub поле не прислал (нет прав администратора):
 * такое поле отличается от эталона.
 */
data class RepositorySettingsFacts(
    val canSquashMerge: Boolean? = null,
    val canMergeCommit: Boolean? = null,
    val canRebaseMerge: Boolean? = null,
    val squashMergeCommitTitle: String? = null,
    val squashMergeCommitMessage: String? = null,
    val shouldDeleteBranchOnMerge: Boolean? = null,
    val canUpdateBranch: Boolean? = null,
    val canAutoMerge: Boolean? = null,
    val hasIssues: Boolean? = null,
    val hasProjects: Boolean? = null,
    val hasWiki: Boolean? = null,
    val hasDiscussions: Boolean? = null,
)

/**
 * Отличия от эталона — одним действием: GitHub меняет поля одним PATCH. Заголовок и тело squash-коммита GitHub
 * принимает только парой — отличается одно, в действие идут оба.
 */
fun RepositorySettingsFacts.decideRepositorySettings(): StepResult {
    val actual = toValues()
    val standard = STANDARD.toValues()
    val differing = standard.keys
        .filter { name -> actual[name] != standard[name] }
    val isSquashChanging = differing.any { name -> name in SQUASH_PAIR }
    val changes = standard.filterKeys { name -> name in differing || (isSquashChanging && name in SQUASH_PAIR) }
        .map { (name, value) ->
            SettingChange(
                name = name,
                from = actual.getValue(name),
                to = value,
            )
        }
    val actions = if (changes.isEmpty()) {
        emptyList()
    } else {
        listOf(RepositorySetupAction.UpdateRepositorySettings(changes = changes))
    }
    return StepResult(
        area = AREA,
        actions = actions,
        messages = emptyList(),
    )
}

// Имена — поля `gh api`, значения — строками, как их передаёт `-f`/`-F`; `null` → "null", как `tostring` старого шага.
private fun RepositorySettingsFacts.toValues(): Map<String, String> {
    return mapOf(
        "allow_squash_merge" to canSquashMerge.toString(),
        "allow_merge_commit" to canMergeCommit.toString(),
        "allow_rebase_merge" to canRebaseMerge.toString(),
        SQUASH_TITLE to squashMergeCommitTitle.toString(),
        SQUASH_MESSAGE to squashMergeCommitMessage.toString(),
        "delete_branch_on_merge" to shouldDeleteBranchOnMerge.toString(),
        "allow_update_branch" to canUpdateBranch.toString(),
        "allow_auto_merge" to canAutoMerge.toString(),
        "has_issues" to hasIssues.toString(),
        "has_projects" to hasProjects.toString(),
        "has_wiki" to hasWiki.toString(),
        "has_discussions" to hasDiscussions.toString(),
    )
}
