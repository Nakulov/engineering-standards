package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class RulesetFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "защита: ${case.arg1}" },
        case(
            arg1 = "недоступно на плане",
            arg2 = RulesetFacts.Unavailable,
            arg3 = makeUnavailableRulesetsResult(),
        ),
        case(
            arg1 = "по стандарту, прогон check есть",
            arg2 = makeStandardRulesetsFacts(),
            arg3 = makeOkRulesetsResult(),
        ),
        case(
            arg1 = "чужой ruleset",
            arg2 = makeForeignRulesetFacts(),
            arg3 = makeForeignRulesetResult(),
        ),
        case(
            arg1 = "ruleset'ов нет, CI нет",
            arg2 = makeNoRulesetsFacts(hasWorkflows = false),
            arg3 = makeNoCiCreateResult(),
        ),
        case(
            arg1 = "ruleset'ов нет, workflow без прогона",
            arg2 = makeNoRulesetsFacts(hasWorkflows = true),
            arg3 = makeMissingRunCreateResult(),
        ),
        case(
            arg1 = "нет dev, классическая защита — снять последним",
            arg2 = makeProtectedWithoutDevFacts(),
            arg3 = makeProtectedWithoutDevResult(),
        ),
        case(
            arg1 = "dev: одно одобрение",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeOneApprovalDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "pull_request")),
        ),
        case(
            arg1 = "dev: параметра pull_request нет",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoThreadResolutionDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "pull_request")),
        ),
        case(
            arg1 = "dev: нет deletion",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoDeletionDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "deletion")),
        ),
        case(
            arg1 = "dev: нет non_fast_forward",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoNonFastForwardDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "non_fast_forward")),
        ),
        case(
            arg1 = "dev: нет required_status_checks при прогоне",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeNoChecksDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "required_status_checks")),
        ),
        case(
            arg1 = "dev: лишний тип правила",
            arg2 = makeDevDiffersFacts(dev = makeDevWithRules(rules = makeMergeQueueDevRules())),
            arg3 = makeDevUpdateResult(differing = listOf(element = "merge_queue")),
        ),
        case(
            arg1 = "dev: выключен",
            arg2 = makeDevDiffersFacts(dev = makeDisabledDev()),
            arg3 = makeDevUpdateResult(differing = listOf(element = "enforcement")),
        ),
        case(
            arg1 = "dev: другая ветка",
            arg2 = makeDevDiffersFacts(dev = makeMainIncludeDev()),
            arg3 = makeDevUpdateResult(differing = listOf(element = "include")),
        ),
        case(
            arg1 = "dev: есть обход",
            arg2 = makeDevDiffersFacts(dev = makeBypassedDev()),
            arg3 = makeDevUpdateResult(differing = listOf(element = "bypass_actors")),
        ),
        case(
            arg1 = "dev: цель tag",
            arg2 = makeDevDiffersFacts(dev = makeTagTargetDev()),
            arg3 = makeDevUpdateResult(differing = listOf(element = "target")),
        ),
        case(
            arg1 = "long: нет non_fast_forward",
            arg2 = makeLongDiffersFacts(long = makeLongWithRules(rules = makeNoNonFastForwardLongRules())),
            arg3 = makeLongUpdateResult(differing = listOf(element = "non_fast_forward")),
        ),
        case(
            arg1 = "long: одно одобрение",
            arg2 = makeLongDiffersFacts(long = makeLongWithRules(rules = makeOneApprovalLongRules())),
            arg3 = makeLongUpdateResult(differing = listOf(element = "pull_request")),
        ),
        case(
            arg1 = "long: нет required_status_checks при прогоне",
            arg2 = makeLongDiffersFacts(long = makeLongWithRules(rules = makeNoChecksLongRules())),
            arg3 = makeLongUpdateResult(differing = listOf(element = "required_status_checks")),
        ),
        case(
            arg1 = "long: проверка действует при создании ветки",
            arg2 = makeLongDiffersFacts(long = makeLongWithRules(rules = makeEnforcedOnCreateLongRules())),
            arg3 = makeLongUpdateResult(differing = listOf(element = "required_status_checks")),
        ),
        case(
            arg1 = "tags: нет update",
            arg2 = makeTagsDiffersFacts(tags = makeTagsWithRules(rules = makeNoUpdateTagsRules())),
            arg3 = makeTagsUpdateResult(differing = listOf(element = "update")),
        ),
        case(
            arg1 = "long: check только для PR в dev",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeLongTriggerDeviationResult(),
        ),
        case(
            arg1 = "long: branches dev и long/**",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/**"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeOkRulesetsResult(),
        ),
        case(
            arg1 = "long: branches-ignore dev",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "dev"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeOkRulesetsResult(),
        ),
        case(
            arg1 = "long: branches-ignore long/**",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "long/**"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeLongTriggerDeviationResult(),
        ),
        case(
            arg1 = "long: workflow с check без PR-триггера",
            arg2 = makeTriggerFacts(triggers = emptyList(), unparsedWorkflows = emptyList()),
            arg3 = makeLongTriggerDeviationResult(),
        ),
        case(
            arg1 = "long: второй workflow с check для long/*",
            arg2 = makeTriggerFacts(
                triggers = listOf(
                    PullRequestTrigger.Branches(patterns = listOf(element = "dev")),
                    PullRequestTrigger.Branches(patterns = listOf(element = "long/*")),
                ),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeOkRulesetsResult(),
        ),
        case(
            arg1 = "long: check не из GitHub Actions",
            arg2 = makeTriggerFacts(triggers = null, unparsedWorkflows = emptyList()),
            arg3 = makeTriggerNoteResult(text = RULESETS_NOT_ACTIONS),
        ),
        case(
            arg1 = "long: шаблон с ?",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf("dev", "long/?"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeTriggerNoteResult(text = RULESETS_UNSUPPORTED_PATTERN),
        ),
        case(
            arg1 = "long: шаблон с ? и второй триггер long/**",
            arg2 = makeTriggerFacts(
                triggers = listOf(
                    PullRequestTrigger.Branches(patterns = listOf(element = "long/?")),
                    PullRequestTrigger.Branches(patterns = listOf(element = "long/**")),
                ),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeOkRulesetsResult(),
        ),
        case(
            arg1 = "long: branches-ignore с ?",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.BranchesIgnore(patterns = listOf(element = "long/?"))),
                unparsedWorkflows = emptyList(),
            ),
            arg3 = makeTriggerNoteResult(text = RULESETS_UNSUPPORTED_PATTERN),
        ),
        case(
            arg1 = "long: шаблон с ? и битый YAML",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "long/?"))),
                unparsedWorkflows = listOf(element = "broken.yaml"),
            ),
            arg3 = makeUnsupportedBrokenResult(),
        ),
        case(
            arg1 = "long: битый YAML, check не найден",
            arg2 = makeTriggerFacts(triggers = null, unparsedWorkflows = listOf(element = "broken.yaml")),
            arg3 = makeTriggerNoteResult(text = RULESETS_BROKEN_WORKFLOW),
        ),
        case(
            arg1 = "long: битый YAML, check только для PR в dev",
            arg2 = makeTriggerFacts(
                triggers = listOf(element = PullRequestTrigger.Branches(patterns = listOf(element = "dev"))),
                unparsedWorkflows = listOf(element = "broken.yaml"),
            ),
            arg3 = makeBrokenDevOnlyResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideRulesets()
        }
    }

    shouldReturnTest(
        expected = setOf("standards/dev", "standards/long", "standards/tags"),
        options = TestOptions(name = "имена эталона для сборщика"),
    ) {
        RulesetFacts.STANDARD_NAMES
    }
})
