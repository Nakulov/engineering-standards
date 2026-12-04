package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.serialization.withJson
import io.kotest.core.spec.style.BehaviorSpec

class RulesetRequestSpec : BehaviorSpec({
    val devBranch = "refs/heads/dev"
    val squashMerge = "squash"
    val request = RulesetRequest(
        name = "standards/dev",
        target = "branch",
        enforcement = "active",
        bypassActors = emptyList(),
        conditions = RulesetConditionsDto(
            refName = RefNameConditionDto(
                include = listOf(devBranch),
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
                    mergeMethods = listOf(squashMerge),
                ),
            ),
            RulesetRuleDto(
                type = "required_status_checks",
                parameters = RulesetParametersDto(
                    isStrict = true,
                    statusChecks = listOf(StatusCheckDto(context = "check")),
                ),
            ),
        ),
    )

    withJson(json = GitHubJson.format) {
        shouldEncodeTest(value = request, resource = "dto/github/ruleset_request.json")
        shouldDecodeTest(resource = "dto/github/ruleset_request.json", expected = request)
    }
})
