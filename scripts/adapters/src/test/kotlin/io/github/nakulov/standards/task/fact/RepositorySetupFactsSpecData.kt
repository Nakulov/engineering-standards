package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.action.Label
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule
import io.github.nakulov.standards.setup.ExistingRuleset
import io.github.nakulov.standards.setup.LabelFacts
import io.github.nakulov.standards.setup.PullRequestTrigger
import io.github.nakulov.standards.setup.RepositorySettingsFacts
import io.github.nakulov.standards.setup.RulesetFacts
import io.github.nakulov.standards.task.cli.TaskError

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

const val SETUP_FACTS_RULESETS_PATH = "repos/{owner}/{repo}/rulesets"
const val SETUP_FACTS_RULESET_PAGES = "[[{\"id\":3,\"name\":\"standards/tags\"},{\"id\":9,\"name\":\"legacy\"}]," +
    "[{\"id\":1,\"name\":\"standards/dev\"}]]"
const val SETUP_FACTS_DEV_PAGES = "[[{\"id\":1,\"name\":\"standards/dev\"}]]"
const val SETUP_FACTS_EMPTY_PAGES = "[[]]"
const val SETUP_FACTS_TAGS_RULESET = "{\"id\":3,\"name\":\"standards/tags\",\"target\":\"tag\"," +
    "\"enforcement\":\"active\",\"conditions\":{\"ref_name\":{\"exclude\":[],\"include\":[\"refs/tags/v*\"]}}," +
    "\"rules\":[{\"type\":\"deletion\"},{\"type\":\"update\"},{\"type\":\"non_fast_forward\"}]}"
const val SETUP_FACTS_DEV_RULESET = "{\"id\":1,\"name\":\"standards/dev\",\"target\":\"branch\"," +
    "\"enforcement\":\"evaluate\",\"conditions\":{\"ref_name\":{\"exclude\":[],\"include\":[\"refs/heads/dev\"]}}," +
    "\"rules\":[{\"type\":\"non_fast_forward\"},{\"type\":\"pull_request\",\"parameters\":{" +
    "\"required_approving_review_count\":0,\"dismiss_stale_reviews_on_push\":false," +
    "\"require_code_owner_review\":false,\"require_last_push_approval\":false," +
    "\"allowed_merge_methods\":[\"squash\"]}},{\"type\":\"required_status_checks\",\"parameters\":{" +
    "\"strict_required_status_checks_policy\":true,\"do_not_enforce_on_create\":false," +
    "\"required_status_checks\":[{\"context\":\"check\"}]}}," +
    "{\"type\":\"merge_queue\",\"parameters\":{\"merge_method\":\"SQUASH\"}}]," +
    "\"bypass_actors\":[{\"actor_id\":5,\"actor_type\":\"RepositoryRole\"}]}"
const val SETUP_FACTS_BROKEN_RULESET = "{\"id\":1,\"name\":\"standards/dev\"}"
const val SETUP_FACTS_DEV_BRANCH = "{\"name\":\"dev\"}"
const val SETUP_FACTS_ONE_RUN = "{\"total_count\":1}"
const val SETUP_FACTS_ZERO_COUNT = "{\"total_count\":0}"
const val SETUP_FACTS_TWO_WORKFLOWS = "{\"total_count\":2}"
const val SETUP_FACTS_PROTECTION = "{\"url\":\"https://api.github.com/repos/owner/repo/branches/dev/protection\"}"

const val SETUP_FACTS_WORKFLOW_LISTING = "[{\"name\":\"ci.yml\",\"type\":\"file\"}," +
    "{\"name\":\"README.md\",\"type\":\"file\"},{\"name\":\"broken.yaml\",\"type\":\"file\"}]"
const val SETUP_FACTS_CI_WORKFLOW = "on:\n  pull_request:\n    branches: [dev]\n" +
    "jobs:\n  check:\n    runs-on: ubuntu-latest\n"
const val SETUP_FACTS_BROKEN_WORKFLOW = "on: [push\n"
const val SETUP_FACTS_README_LISTING = "[{\"name\":\"README.md\",\"type\":\"file\"}]"
const val SETUP_FACTS_THREE_WORKFLOWS_LISTING = "[{\"name\":\"my ci.yml\",\"type\":\"file\"}," +
    "{\"name\":\"release.yml\",\"type\":\"file\"},{\"name\":\"extra.yaml\",\"type\":\"file\"}]"
const val SETUP_FACTS_RELEASE_WORKFLOW = "on: push\njobs:\n  build:\n    runs-on: ubuntu-latest\n"
const val SETUP_FACTS_EXTRA_WORKFLOW = "on: pull_request\njobs:\n  check:\n    runs-on: ubuntu-latest\n"
const val SETUP_FACTS_WORKFLOW_READ_MESSAGE = "gh: HTTP 500"

fun makeTagsRulesetArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/rulesets/3")
}

fun makeDevRulesetArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/rulesets/1")
}

fun makeCheckRunsArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/commits/dev/check-runs?check_name=check")
}

fun makeWorkflowsArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/actions/workflows")
}

fun makeDevProtectionArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/branches/dev/protection")
}

fun makeWorkflowFolderArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/contents/.github/workflows?ref=dev")
}

fun makeCiWorkflowArgs(): List<String> {
    return listOf(
        "api",
        "-H",
        "Accept: application/vnd.github.raw+json",
        "repos/{owner}/{repo}/contents/.github/workflows/ci.yml?ref=dev",
    )
}

fun makeBrokenWorkflowArgs(): List<String> {
    return listOf(
        "api",
        "-H",
        "Accept: application/vnd.github.raw+json",
        "repos/{owner}/{repo}/contents/.github/workflows/broken.yaml?ref=dev",
    )
}

fun makeSpacedWorkflowArgs(): List<String> {
    return makeWorkflowArgs(encodedName = "my%20ci.yml")
}

fun makeReleaseWorkflowArgs(): List<String> {
    return makeWorkflowArgs(encodedName = "release.yml")
}

fun makeExtraWorkflowArgs(): List<String> {
    return makeWorkflowArgs(encodedName = "extra.yaml")
}

fun makeWorkflowReadFailure(): TaskError.Failure {
    return TaskError.Failure(message = SETUP_FACTS_WORKFLOW_READ_MESSAGE)
}

private fun makeWorkflowArgs(encodedName: String): List<String> {
    return listOf(
        "api",
        "-H",
        "Accept: application/vnd.github.raw+json",
        "repos/{owner}/{repo}/contents/.github/workflows/$encodedName?ref=dev",
    )
}

// tags: ключа bypass_actors нет → обходов 0. dev: enforcement evaluate → выключен, параметра thread resolution нет →
// null, merge_queue → Other, один обход.
fun makeTagsAndDevRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = listOf(
            ExistingRuleset(id = 3L, ruleset = makeStandardTagsRuleset()),
            ExistingRuleset(id = 1L, ruleset = makeEvaluatedDevRuleset()),
        ),
        foreignNames = listOf(element = "legacy"),
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = false,
    )
}

fun makeNoDevRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = false,
        hasWorkflows = false,
        isDevProtected = false,
    )
}

fun makeProtectedNoRunRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = false,
        hasWorkflows = true,
        isDevProtected = true,
    )
}

// README.md — не workflow: не читается; broken.yaml — битый YAML, ci.yml — check только для PR в dev.
fun makeDevWorkflowRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = false,
        unparsedWorkflows = listOf(element = "broken.yaml"),
        checkTriggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
    )
}

// В папке нет .yml/.yaml: ни одного прочитанного workflow, триггеров нет (null), битых нет.
fun makeNoWorkflowFilesRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = false,
    )
}

// «my ci.yml» — check для PR в dev, release.yml — без check, extra.yaml — check для любого PR: триггеры склеены.
fun makeMergedWorkflowsRulesetFacts(): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = false,
        checkTriggers = listOf(
            PullRequestTrigger.Branches(patterns = listOf(element = "dev")),
            PullRequestTrigger.AnyBranch,
        ),
    )
}

private fun makeStandardTagsRuleset(): Ruleset {
    return Ruleset(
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
    )
}

private fun makeEvaluatedDevRuleset(): Ruleset {
    return Ruleset(
        name = "standards/dev",
        target = "branch",
        include = listOf(element = "refs/heads/dev"),
        isActive = false,
        bypassCount = 1,
        rules = listOf(
            RulesetRule.NonFastForward,
            RulesetRule.PullRequest(
                requiredApprovals = 0,
                shouldDismissStaleReviews = false,
                isCodeOwnerReviewRequired = false,
                isLastPushApprovalRequired = false,
                mergeMethods = listOf(element = "squash"),
            ),
            RulesetRule.RequiredChecks(
                isStrict = true,
                contexts = listOf(element = "check"),
                isSkippedOnCreate = false,
            ),
            RulesetRule.Other(type = "merge_queue"),
        ),
    )
}

const val SETUP_FACTS_LABELS_PATH = "repos/{owner}/{repo}/labels"
const val SETUP_FACTS_LABELS_TEMPLATE = "/install/templates/github/labels.yml"
const val SETUP_FACTS_LABELS_YML = "- name: type:task\n  color: 0E8A16\n" +
    "  description: \"Тип: задача — изменение с решением и PR\"\n"
const val SETUP_FACTS_LABEL_PAGES = "[[{\"name\":\"type:task\",\"color\":\"0e8a16\",\"description\":\"Задача\"}," +
    "{\"name\":\"bug\",\"color\":\"d73a4a\",\"description\":null}]," +
    "[{\"name\":\"good first issue\",\"color\":\"7057ff\",\"description\":\"Good for newcomers\"}," +
    "{\"name\":\"epic\",\"color\":\"3e4b9e\"}]]"
const val SETUP_FACTS_ONE_ISSUE = "[{\"number\":12}]"
const val SETUP_FACTS_NO_ISSUES = "[]"
const val SETUP_FACTS_BROKEN_LABELS = "[[{\"name\":\"bug\"}]]"
const val SETUP_FACTS_NO_LABELS_MESSAGE = "templates/github/labels.yml: нет в установке task — переустановите"
const val SETUP_FACTS_UNREADABLE_LABELS_MESSAGE = "/install/templates/github/labels.yml: не прочитан — проверьте права"

fun makeBugUsageArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/issues?state=all&per_page=1&labels=bug")
}

fun makeGoodFirstIssueUsageArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/issues?state=all&per_page=1&labels=good%20first%20issue")
}

fun makeRepositoryLabelFacts(): LabelFacts {
    return LabelFacts(
        standard = listOf(
            Label(
                name = "type:task",
                color = "0E8A16",
                description = "Тип: задача — изменение с решением и PR",
            ),
        ),
        actual = listOf(
            Label(
                name = "type:task",
                color = "0e8a16",
                description = "Задача",
            ),
            Label(
                name = "bug",
                color = "d73a4a",
                description = "",
            ),
            Label(
                name = "good first issue",
                color = "7057ff",
                description = "Good for newcomers",
            ),
            Label(
                name = "epic",
                color = "3e4b9e",
                description = "",
            ),
        ),
        usedDefaults = setOf(element = "bug"),
    )
}
