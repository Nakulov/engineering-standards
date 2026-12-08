package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule
import io.github.nakulov.standards.action.SettingChange

fun makeRepositorySettingsUpdate(): RepositorySetupAction.UpdateRepositorySettings {
    return RepositorySetupAction.UpdateRepositorySettings(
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

fun makeRepositorySettingsPatchArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "PATCH",
        "repos/{owner}/{repo}",
        "-f",
        "squash_merge_commit_title=PR_TITLE",
        "-f",
        "squash_merge_commit_message=PR_BODY",
        "-F",
        "has_wiki=false",
    )
}

const val RULESET_WRITE_RESPONSE = "{\"id\":7}"
const val TAGS_RULESET_BODY = "{\"name\":\"standards/tags\",\"target\":\"tag\",\"enforcement\":\"active\"," +
    "\"bypass_actors\":[],\"conditions\":{\"ref_name\":{\"include\":[\"refs/tags/v*\"],\"exclude\":[]}}," +
    "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"update\"},{\"type\":\"non_fast_forward\"}]}"
const val DEV_RULESET_BODY = "{\"name\":\"standards/dev\",\"target\":\"branch\",\"enforcement\":\"disabled\"," +
    "\"bypass_actors\":[],\"conditions\":{\"ref_name\":{\"include\":[\"refs/heads/dev\"],\"exclude\":[]}}," +
    "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"non_fast_forward\"},{\"type\":\"pull_request\",\"parameters\":{" +
    "\"required_approving_review_count\":0,\"dismiss_stale_reviews_on_push\":false," +
    "\"require_code_owner_review\":false,\"require_last_push_approval\":false," +
    "\"required_review_thread_resolution\":true,\"allowed_merge_methods\":[\"squash\"]}}," +
    "{\"type\":\"required_status_checks\",\"parameters\":{\"strict_required_status_checks_policy\":true," +
    "\"required_status_checks\":[{\"context\":\"check\"}],\"do_not_enforce_on_create\":false}}]}"

fun makeTagsRulesetCreate(): RepositorySetupAction.CreateRuleset {
    return RepositorySetupAction.CreateRuleset(
        ruleset = Ruleset(
            name = "standards/tags",
            target = "tag",
            include = listOf(element = "refs/tags/v*"),
            isActive = true,
            bypassCount = 0,
            rules = listOf(
                RulesetRule.Deletion,
                RulesetRule.Update,
                RulesetRule.NonFastForward,
            ),
        ),
    )
}

// isActive = false — в теле disabled: обработчик пишет то, что в действии, а не эталон.
fun makeDevRulesetUpdate(): RepositorySetupAction.UpdateRuleset {
    return RepositorySetupAction.UpdateRuleset(
        id = 7L,
        ruleset = Ruleset(
            name = "standards/dev",
            target = "branch",
            include = listOf(element = "refs/heads/dev"),
            isActive = false,
            bypassCount = 0,
            rules = listOf(
                RulesetRule.Deletion,
                RulesetRule.NonFastForward,
                RulesetRule.PullRequest(
                    requiredApprovals = 0,
                    shouldDismissStaleReviews = false,
                    isCodeOwnerReviewRequired = false,
                    isLastPushApprovalRequired = false,
                    isThreadResolutionRequired = true,
                    mergeMethods = listOf(element = "squash"),
                ),
                RulesetRule.RequiredChecks(
                    isStrict = true,
                    contexts = listOf(element = "check"),
                    isSkippedOnCreate = false,
                ),
            ),
        ),
        differing = listOf(element = "pull_request"),
    )
}

fun makeDevProtectionDelete(): RepositorySetupAction.DeleteBranchProtection {
    return RepositorySetupAction.DeleteBranchProtection(branch = "dev")
}

fun makeRulesetCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/rulesets",
        "--input",
        "-",
    )
}

fun makeDevRulesetUpdateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "PUT",
        "repos/{owner}/{repo}/rulesets/7",
        "--input",
        "-",
    )
}

fun makeDevProtectionDeleteArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "DELETE",
        "repos/{owner}/{repo}/branches/dev/protection",
    )
}
