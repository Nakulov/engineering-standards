package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule

const val RULESETS_AREA = "защита"
const val DEV_RULESET_ID = 1L
const val LONG_RULESET_ID = 2L
const val TAGS_RULESET_ID = 3L
const val RULESETS_UNAVAILABLE = "приватный репозиторий на бесплатном плане — защиты веток и тегов нет"
const val RULESETS_NO_CI = "обязательной проверки нет: CI не настроен"
const val RULESETS_MISSING_RUN = "workflow есть, а прогона check на dev нет — обязательная проверка должна " +
    "называться check"
const val RULESETS_FOREIGN = "ruleset вне стандарта: legacy"
const val RULESETS_NO_LONG_TRIGGER = "standards/long ждёт check, а workflow с check не запускается для PR в " +
    "long/** — добавьте long/** в on.pull_request.branches"
const val RULESETS_NOT_ACTIONS = "check не из workflow GitHub Actions на dev — запуск для PR в long/** не проверен"
const val RULESETS_UNSUPPORTED_PATTERN = "фильтр веток workflow с check — шаблон с !, ?, + или [] — запуск для PR в " +
    "long/** не проверен"
const val RULESETS_BROKEN_WORKFLOW = "broken.yaml: YAML не разобран — запуск check для PR в long/** по нему не проверен"

fun makeUnavailableRulesetsResult(): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.UNAVAILABLE, text = RULESETS_UNAVAILABLE)),
    )
}

fun makeStandardRulesetsFacts(): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = makeStandardExistingRulesets(),
        foreignNames = emptyList(),
        isDevProtected = false,
    )
}

fun makeOkRulesetsResult(): StepResult {
    return makeRulesetsResult(actions = emptyList(), messages = emptyList())
}

fun makeForeignRulesetFacts(): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = makeStandardExistingRulesets(),
        foreignNames = listOf(element = "legacy"),
        isDevProtected = false,
    )
}

fun makeForeignRulesetResult(): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(StepMessage(kind = MessageKind.NOTE, text = RULESETS_FOREIGN)),
    )
}

fun makeProtectedWithoutDevFacts(): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = listOf(
            ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
            ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
        ),
        foreignNames = emptyList(),
        isDevProtected = true,
    )
}

fun makeProtectedWithoutDevResult(): StepResult {
    return makeRulesetsResult(
        actions = listOf(
            RepositorySetupAction.CreateRuleset(ruleset = makeStandardDev()),
            RepositorySetupAction.DeleteBranchProtection(branch = "dev"),
        ),
        messages = emptyList(),
    )
}

fun makeNoRulesetsFacts(hasWorkflows: Boolean): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = emptyList(),
        foreignNames = emptyList(),
        hasCheckRun = false,
        hasWorkflows = hasWorkflows,
        isDevProtected = false,
    )
}

fun makeNoCiCreateResult(): StepResult {
    return makeRulesetsResult(
        actions = makeCreateWithoutChecks(),
        messages = listOf(StepMessage(kind = MessageKind.WAITING_CI, text = RULESETS_NO_CI)),
    )
}

fun makeMissingRunCreateResult(): StepResult {
    return makeRulesetsResult(
        actions = makeCreateWithoutChecks(),
        messages = listOf(StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_MISSING_RUN)),
    )
}

fun makeTriggerFacts(triggers: List<PullRequestTrigger>?, unparsedWorkflows: List<String>): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = makeStandardExistingRulesets(),
        foreignNames = emptyList(),
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = false,
        unparsedWorkflows = unparsedWorkflows,
        checkTriggers = triggers,
    )
}

fun makeLongTriggerDeviationResult(): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(element = StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_NO_LONG_TRIGGER)),
    )
}

fun makeTriggerNoteResult(text: String): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(element = StepMessage(kind = MessageKind.NOTE, text = text)),
    )
}

fun makeUnsupportedBrokenResult(): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(
            StepMessage(kind = MessageKind.NOTE, text = RULESETS_UNSUPPORTED_PATTERN),
            StepMessage(kind = MessageKind.NOTE, text = RULESETS_BROKEN_WORKFLOW),
        ),
    )
}

fun makeBrokenDevOnlyResult(): StepResult {
    return makeRulesetsResult(
        actions = emptyList(),
        messages = listOf(
            StepMessage(kind = MessageKind.DEVIATION, text = RULESETS_NO_LONG_TRIGGER),
            StepMessage(kind = MessageKind.NOTE, text = RULESETS_BROKEN_WORKFLOW),
        ),
    )
}

fun makeDevDiffersFacts(dev: Ruleset): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = listOf(
            ExistingRuleset(id = DEV_RULESET_ID, ruleset = dev),
            ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
            ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
        ),
        foreignNames = emptyList(),
        isDevProtected = false,
    )
}

fun makeDevUpdateResult(differing: List<String>): StepResult {
    return makeRulesetsResult(
        actions = listOf(
            RepositorySetupAction.UpdateRuleset(
                id = DEV_RULESET_ID,
                ruleset = makeStandardDev(),
                differing = differing,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeLongDiffersFacts(long: Ruleset): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = listOf(
            ExistingRuleset(id = DEV_RULESET_ID, ruleset = makeStandardDev()),
            ExistingRuleset(id = LONG_RULESET_ID, ruleset = long),
            ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
        ),
        foreignNames = emptyList(),
        isDevProtected = false,
    )
}

fun makeLongUpdateResult(differing: List<String>): StepResult {
    return makeRulesetsResult(
        actions = listOf(
            RepositorySetupAction.UpdateRuleset(
                id = LONG_RULESET_ID,
                ruleset = makeStandardLong(),
                differing = differing,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeTagsDiffersFacts(tags: Ruleset): RulesetFacts.Available {
    return makeCheckedFacts(
        rulesets = listOf(
            ExistingRuleset(id = DEV_RULESET_ID, ruleset = makeStandardDev()),
            ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
            ExistingRuleset(id = TAGS_RULESET_ID, ruleset = tags),
        ),
        foreignNames = emptyList(),
        isDevProtected = false,
    )
}

fun makeTagsUpdateResult(differing: List<String>): StepResult {
    return makeRulesetsResult(
        actions = listOf(
            RepositorySetupAction.UpdateRuleset(
                id = TAGS_RULESET_ID,
                ruleset = makeStandardTags(),
                differing = differing,
            ),
        ),
        messages = emptyList(),
    )
}

fun makeDevWithRules(rules: List<RulesetRule>): Ruleset {
    return makeBranchRuleset(
        name = "standards/dev",
        include = "refs/heads/dev",
        isActive = true,
        bypassCount = 0,
        rules = rules,
    )
}

fun makeLongWithRules(rules: List<RulesetRule>): Ruleset {
    return makeBranchRuleset(
        name = "standards/long",
        include = "refs/heads/long/**",
        isActive = true,
        bypassCount = 0,
        rules = rules,
    )
}

fun makeTagsWithRules(rules: List<RulesetRule>): Ruleset {
    return makeTagRuleset(
        name = "standards/tags",
        include = "refs/tags/v*",
        rules = rules,
    )
}

fun makeDisabledDev(): Ruleset {
    return makeBranchRuleset(
        name = "standards/dev",
        include = "refs/heads/dev",
        isActive = false,
        bypassCount = 0,
        rules = makeStandardDevRules(),
    )
}

fun makeMainIncludeDev(): Ruleset {
    return makeBranchRuleset(
        name = "standards/dev",
        include = "refs/heads/main",
        isActive = true,
        bypassCount = 0,
        rules = makeStandardDevRules(),
    )
}

fun makeBypassedDev(): Ruleset {
    return makeBranchRuleset(
        name = "standards/dev",
        include = "refs/heads/dev",
        isActive = true,
        bypassCount = 1,
        rules = makeStandardDevRules(),
    )
}

fun makeTagTargetDev(): Ruleset {
    return makeTagRuleset(
        name = "standards/dev",
        include = "refs/heads/dev",
        rules = makeStandardDevRules(),
    )
}

fun makeOneApprovalDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        makePullRequest(requiredApprovals = 1, isThreadResolutionRequired = true),
        makeDevRequiredChecks(),
    )
}

fun makeNoThreadResolutionDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        makePullRequest(requiredApprovals = 0, isThreadResolutionRequired = null),
        makeDevRequiredChecks(),
    )
}

fun makeNoDeletionDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.NonFastForward,
        makeStandardPullRequest(),
        makeDevRequiredChecks(),
    )
}

fun makeNoNonFastForwardDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        makeStandardPullRequest(),
        makeDevRequiredChecks(),
    )
}

fun makeNoChecksDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        makeStandardPullRequest(),
    )
}

fun makeMergeQueueDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        makeStandardPullRequest(),
        makeDevRequiredChecks(),
        RulesetRule.Other(type = "merge_queue"),
    )
}

fun makeNoNonFastForwardLongRules(): List<RulesetRule> {
    return listOf(makeStandardPullRequest(), makeLongRequiredChecks())
}

fun makeOneApprovalLongRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.NonFastForward,
        makePullRequest(requiredApprovals = 1, isThreadResolutionRequired = true),
        makeLongRequiredChecks(),
    )
}

fun makeNoChecksLongRules(): List<RulesetRule> {
    return listOf(RulesetRule.NonFastForward, makeStandardPullRequest())
}

// Эталон long до исправления: проверка действует и при создании ветки — task plan --long не пушит ветку.
fun makeEnforcedOnCreateLongRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.NonFastForward,
        makeStandardPullRequest(),
        makeRequiredChecks(isSkippedOnCreate = false),
    )
}

fun makeNoUpdateTagsRules(): List<RulesetRule> {
    return listOf(RulesetRule.Deletion, RulesetRule.NonFastForward)
}

private fun makeStandardDev(): Ruleset {
    return makeDevWithRules(rules = makeStandardDevRules())
}

private fun makeStandardLong(): Ruleset {
    return makeLongWithRules(
        rules = listOf(
            RulesetRule.NonFastForward,
            makeStandardPullRequest(),
            makeLongRequiredChecks(),
        ),
    )
}

private fun makeStandardTags(): Ruleset {
    return makeTagsWithRules(
        rules = listOf(
            RulesetRule.Deletion,
            RulesetRule.Update,
            RulesetRule.NonFastForward,
        ),
    )
}

private fun makeStandardExistingRulesets(): List<ExistingRuleset> {
    return listOf(
        ExistingRuleset(id = DEV_RULESET_ID, ruleset = makeStandardDev()),
        ExistingRuleset(id = LONG_RULESET_ID, ruleset = makeStandardLong()),
        ExistingRuleset(id = TAGS_RULESET_ID, ruleset = makeStandardTags()),
    )
}

// Прогона check нет — в эталонах dev и long нет required_status_checks.
private fun makeCreateWithoutChecks(): List<RepositorySetupAction> {
    return listOf(
        RepositorySetupAction.CreateRuleset(ruleset = makeDevWithRules(rules = makeNoChecksDevRules())),
        RepositorySetupAction.CreateRuleset(ruleset = makeLongWithRules(rules = makeNoChecksLongRules())),
        RepositorySetupAction.CreateRuleset(ruleset = makeStandardTags()),
    )
}

private fun makeStandardDevRules(): List<RulesetRule> {
    return listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        makeStandardPullRequest(),
        makeDevRequiredChecks(),
    )
}

private fun makeStandardPullRequest(): RulesetRule.PullRequest {
    return makePullRequest(requiredApprovals = 0, isThreadResolutionRequired = true)
}

private fun makePullRequest(requiredApprovals: Int, isThreadResolutionRequired: Boolean?): RulesetRule.PullRequest {
    return RulesetRule.PullRequest(
        requiredApprovals = requiredApprovals,
        shouldDismissStaleReviews = false,
        isCodeOwnerReviewRequired = false,
        isLastPushApprovalRequired = false,
        isThreadResolutionRequired = isThreadResolutionRequired,
        mergeMethods = listOf(element = "squash"),
    )
}

private fun makeDevRequiredChecks(): RulesetRule.RequiredChecks {
    return makeRequiredChecks(isSkippedOnCreate = false)
}

private fun makeLongRequiredChecks(): RulesetRule.RequiredChecks {
    return makeRequiredChecks(isSkippedOnCreate = true)
}

private fun makeRequiredChecks(isSkippedOnCreate: Boolean): RulesetRule.RequiredChecks {
    return RulesetRule.RequiredChecks(
        isStrict = true,
        contexts = listOf(element = "check"),
        isSkippedOnCreate = isSkippedOnCreate,
    )
}

private fun makeCheckedFacts(
    rulesets: List<ExistingRuleset>,
    foreignNames: List<String>,
    isDevProtected: Boolean,
): RulesetFacts.Available {
    return RulesetFacts.Available(
        rulesets = rulesets,
        foreignNames = foreignNames,
        hasCheckRun = true,
        hasWorkflows = false,
        isDevProtected = isDevProtected,
        checkTriggers = listOf(element = PullRequestTrigger.AnyBranch),
    )
}

private fun makeBranchRuleset(
    name: String,
    include: String,
    isActive: Boolean,
    bypassCount: Int,
    rules: List<RulesetRule>,
): Ruleset {
    return Ruleset(
        name = name,
        target = "branch",
        include = listOf(include),
        isActive = isActive,
        bypassCount = bypassCount,
        rules = rules,
    )
}

private fun makeTagRuleset(
    name: String,
    include: String,
    rules: List<RulesetRule>,
): Ruleset {
    return Ruleset(
        name = name,
        target = "tag",
        include = listOf(include),
        isActive = true,
        bypassCount = 0,
        rules = rules,
    )
}

private fun makeRulesetsResult(actions: List<RepositorySetupAction>, messages: List<StepMessage>): StepResult {
    return StepResult(
        area = RULESETS_AREA,
        actions = actions,
        messages = messages,
    )
}
