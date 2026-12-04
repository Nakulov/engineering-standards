package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class RulesetRuleSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "тип в API: ${case.arg2}" },
        case(arg1 = RulesetRule.Deletion, arg2 = "deletion"),
        case(arg1 = RulesetRule.NonFastForward, arg2 = "non_fast_forward"),
        case(arg1 = RulesetRule.Update, arg2 = "update"),
        case(arg1 = RulesetRule.PullRequest(), arg2 = "pull_request"),
        case(arg1 = RulesetRule.RequiredChecks(), arg2 = "required_status_checks"),
        case(arg1 = RulesetRule.Other(type = "merge_queue"), arg2 = "merge_queue"),
    ) { rule, expected ->
        shouldReturnTest(expected) {
            rule.type
        }
    }
})
