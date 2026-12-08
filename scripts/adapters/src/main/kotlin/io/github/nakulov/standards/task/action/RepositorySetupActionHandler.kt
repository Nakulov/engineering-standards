package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.RefNameConditionDto
import io.github.nakulov.standards.task.github.RulesetConditionsDto
import io.github.nakulov.standards.task.github.RulesetParametersDto
import io.github.nakulov.standards.task.github.RulesetRequest
import io.github.nakulov.standards.task.github.RulesetRuleDto
import io.github.nakulov.standards.task.github.StatusCheckDto
import jakarta.inject.Inject
import kotlinx.serialization.serializer

private const val BOOLEAN_FIELD = "-F"
private const val STRING_FIELD = "-f"
private const val METHOD = "--method"
private const val RULESETS = "$REPOSITORY/rulesets"
private const val ACTIVE = "active"
private const val DISABLED = "disabled"

/** Выполнение действий шагов `setup` над репозиторием GitHub. Новый тип [RepositorySetupAction] — ветка здесь. */
class RepositorySetupActionHandler
@Inject constructor(
    private val gitHub: GitHub,
    private val labels: LabelActionHandler,
) {

    fun perform(action: RepositorySetupAction) {
        when (action) {
            is RepositorySetupAction.UpdateRepositorySettings -> updateSettings(action)
            is RepositorySetupAction.CreateRuleset -> createRuleset(action)
            is RepositorySetupAction.UpdateRuleset -> updateRuleset(action)
            is RepositorySetupAction.DeleteBranchProtection -> deleteBranchProtection(action)
            is RepositorySetupAction.LabelAction -> labels.perform(action)
        }
    }

    private fun updateSettings(action: RepositorySetupAction.UpdateRepositorySettings) {
        val fields = action.changes
            .flatMap { change -> listOf(toFieldFlag(change.to), "${change.name}=${change.to}") }
        val patch = listOf(
            API,
            METHOD,
            "PATCH",
            REPOSITORY,
        )
        gitHub.write(patch + fields)
    }

    // -F передаёт true/false JSON-булевым, -f — строкой: булево поле GitHub строку "true" не принимает.
    private fun toFieldFlag(value: String): String {
        return if (value == "true" || value == "false") BOOLEAN_FIELD else STRING_FIELD
    }

    private fun createRuleset(action: RepositorySetupAction.CreateRuleset) {
        sendRuleset(
            method = "POST",
            path = RULESETS,
            ruleset = action.ruleset,
        )
    }

    private fun updateRuleset(action: RepositorySetupAction.UpdateRuleset) {
        sendRuleset(
            method = "PUT",
            path = "$RULESETS/${action.id}",
            ruleset = action.ruleset,
        )
    }

    private fun deleteBranchProtection(action: RepositorySetupAction.DeleteBranchProtection) {
        gitHub.write(
            listOf(
                API,
                METHOD,
                "DELETE",
                "$REPOSITORY/branches/${action.branch}/protection",
            ),
        )
    }

    // Тело — в stdin `gh` (`--input -`): временный файл остался бы на диске после `kill -9`.
    private fun sendRuleset(
        method: String,
        path: String,
        ruleset: Ruleset,
    ) {
        val body = GitHubJson.format
            .encodeToString(serializer<RulesetRequest>(), toRequest(ruleset))
        val args = listOf(
            API,
            METHOD,
            method,
            path,
            "--input",
            "-",
        )
        gitHub.write(args, input = body)
    }

    // Обходов стандарт не допускает: пустой список снимает чужие.
    private fun toRequest(ruleset: Ruleset): RulesetRequest {
        return RulesetRequest(
            name = ruleset.name,
            target = ruleset.target,
            enforcement = if (ruleset.isActive) ACTIVE else DISABLED,
            bypassActors = emptyList(),
            conditions = RulesetConditionsDto(
                refName = RefNameConditionDto(
                    include = ruleset.include,
                    exclude = emptyList(),
                ),
            ),
            rules = ruleset.rules
                .map { rule -> RulesetRuleDto(type = rule.type, parameters = toParameters(rule)) },
        )
    }

    // Параметры есть только у pull_request и required_status_checks; у остальных правил GitHub их не ждёт.
    private fun toParameters(rule: RulesetRule): RulesetParametersDto? {
        return when (rule) {
            is RulesetRule.PullRequest -> RulesetParametersDto(
                requiredApprovals = rule.requiredApprovals,
                shouldDismissStaleReviews = rule.shouldDismissStaleReviews,
                isCodeOwnerReviewRequired = rule.isCodeOwnerReviewRequired,
                isLastPushApprovalRequired = rule.isLastPushApprovalRequired,
                isThreadResolutionRequired = rule.isThreadResolutionRequired,
                mergeMethods = rule.mergeMethods,
            )

            is RulesetRule.RequiredChecks -> RulesetParametersDto(
                isStrict = rule.isStrict,
                statusChecks = rule.contexts
                    ?.map { context -> StatusCheckDto(context = context) },
                isSkippedOnCreate = rule.isSkippedOnCreate,
            )

            RulesetRule.Deletion, RulesetRule.NonFastForward, RulesetRule.Update, is RulesetRule.Other -> null
        }
    }
}
