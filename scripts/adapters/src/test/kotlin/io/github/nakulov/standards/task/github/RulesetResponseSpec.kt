package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RulesetResponseSpec : BehaviorSpec({
    val response = RulesetResponse(
        id = 7,
        name = "standards/dev",
        target = "branch",
        enforcement = "active",
        conditions = RulesetConditionsDto(
            refName = RefNameConditionDto(
                include = listOf(element = "refs/heads/dev"),
                exclude = emptyList(),
            ),
        ),
        rules = listOf(
            RulesetRuleDto(type = "deletion"),
            RulesetRuleDto(type = "non_fast_forward"),
            RulesetRuleDto(
                type = "pull_request",
                parameters = RulesetParametersDto(
                    requiredApprovals = 0,
                    shouldDismissStaleReviews = false,
                    isCodeOwnerReviewRequired = false,
                    isLastPushApprovalRequired = false,
                    isThreadResolutionRequired = true,
                    mergeMethods = listOf(element = "squash"),
                ),
            ),
            RulesetRuleDto(
                type = "required_status_checks",
                parameters = RulesetParametersDto(
                    isStrict = true,
                    statusChecks = listOf(StatusCheckDto(context = "check")),
                    isSkippedOnCreate = false,
                ),
            ),
        ),
        bypassActors = emptyList(),
    )

    withJson(json = GitHubJson.format) {
        shouldDecodeTest(resource = "dto/github/ruleset.json", expected = response)
    }
})
