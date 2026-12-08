package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.action.Label
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule
import io.github.nakulov.standards.fact.RepositorySetupFactSource
import io.github.nakulov.standards.setup.ExistingRuleset
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.setup.LabelFacts
import io.github.nakulov.standards.setup.RepositorySettingsFacts
import io.github.nakulov.standards.setup.RulesetFacts
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.GitHub.Companion.API
import io.github.nakulov.standards.task.github.GitHub.Companion.LABELS
import io.github.nakulov.standards.task.github.GitHub.Companion.REPOSITORY
import io.github.nakulov.standards.task.github.GitHub.Companion.encodeUrlPart
import io.github.nakulov.standards.task.github.GitHubJson
import io.github.nakulov.standards.task.github.LabelDto
import io.github.nakulov.standards.task.github.RepositorySettingsResponse
import io.github.nakulov.standards.task.github.RulesetResponse
import io.github.nakulov.standards.task.github.RulesetRuleDto
import io.github.nakulov.standards.task.github.RulesetSummaryDto
import io.github.nakulov.standards.task.github.TotalCountResponse
import jakarta.inject.Inject
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.serializer
import java.io.IOException
import kotlin.io.path.notExists
import kotlin.io.path.readText

private const val RULESETS = "$REPOSITORY/rulesets"
private const val DEV_BRANCH = "$REPOSITORY/branches/${InitialBranchFacts.DEV}"
private const val CHECK_RUNS = "$REPOSITORY/commits/${InitialBranchFacts.DEV}/check-runs?check_name=" +
    RulesetFacts.REQUIRED_CHECK
private const val WORKFLOWS = "$REPOSITORY/actions/workflows"
private const val ACTIVE = "active"
private val SUMMARY_PAGES = serializer<List<List<RulesetSummaryDto>>>()
private const val LABELS_TEMPLATE = "templates/github/labels.yml"
private const val NOT_INSTALLED = "нет в установке task — переустановите"
private val LABEL_PAGES = serializer<List<List<LabelDto>>>()

/**
 * Факты шагов `setup` над репозиторием GitHub: `gh api` с разбором по DTO. Ошибки `gh` и ответ не по DTO идут дальше
 * без обёртки, как в [RepositoryBranchFacts].
 */
class RepositorySetupFacts
@Inject constructor(
    private val gitHub: GitHub,
    private val launch: Launch,
    private val devWorkflows: DevWorkflowFacts,
) : RepositorySetupFactSource {

    override fun getRepositorySettings(): RepositorySettingsFacts {
        val response = GitHubJson.decode(serializer<RepositorySettingsResponse>(), gitHub.read(listOf(API, REPOSITORY)))
        return RepositorySettingsFacts(
            canSquashMerge = response.canSquashMerge,
            canMergeCommit = response.canMergeCommit,
            canRebaseMerge = response.canRebaseMerge,
            squashMergeCommitTitle = response.squashMergeCommitTitle,
            squashMergeCommitMessage = response.squashMergeCommitMessage,
            shouldDeleteBranchOnMerge = response.shouldDeleteBranchOnMerge,
            canUpdateBranch = response.canUpdateBranch,
            canAutoMerge = response.canAutoMerge,
            hasIssues = response.hasIssues,
            hasProjects = response.hasProjects,
            hasWiki = response.hasWiki,
            hasDiscussions = response.hasDiscussions,
        )
    }

    override fun getRulesets(): RulesetFacts {
        val pages = gitHub.readPagesUnlessPlanLimited(RULESETS) ?: return RulesetFacts.Unavailable
        val (standard, foreign) = GitHubJson.decode(SUMMARY_PAGES, pages)
            .flatten()
            .partition { summary -> summary.name in RulesetFacts.STANDARD_NAMES }
        val rulesets = standard.map { summary -> readRuleset(summary.id) }
        val hasCheckRun = hasDevCheckRun()
        val hasWorkflows = !hasCheckRun && countTotal(WORKFLOWS) > 0
        val workflows = if (hasCheckRun) devWorkflows.read() else DevWorkflows.NONE
        val protection = gitHub.findOrNull(listOf(API, "$DEV_BRANCH/protection"))
        return RulesetFacts.Available(
            rulesets = rulesets,
            foreignNames = foreign.map { summary -> summary.name },
            hasCheckRun = hasCheckRun,
            hasWorkflows = hasWorkflows,
            isDevProtected = protection != null,
            unparsedWorkflows = workflows.unparsed,
            checkTriggers = workflows.checkTriggers,
        )
    }

    // Эталон — до запросов к GitHub: сломанная установка падает сразу, без лишних вызовов `gh`.
    override fun getLabels(): LabelFacts {
        val standard = LabelFacts.parseLabels(text = readLabelsTemplate(), file = LABELS_TEMPLATE)
        val actual = GitHubJson.decode(LABEL_PAGES, gitHub.readPages(LABELS))
            .flatten()
            .map { label -> toLabel(label) }
        val usedDefaults = actual.map { label -> label.name }
            .filter { name -> name in LabelFacts.GITHUB_DEFAULTS && isLabelUsed(name) }
            .toSet()
        return LabelFacts(
            standard = standard,
            actual = actual,
            usedDefaults = usedDefaults,
        )
    }

    // Любой enforcement, кроме active (evaluate, disabled), — ruleset не действует.
    private fun readRuleset(id: Long): ExistingRuleset {
        val response = GitHubJson.decode(serializer<RulesetResponse>(), gitHub.read(listOf(API, "$RULESETS/$id")))
        return ExistingRuleset(
            id = response.id,
            ruleset = Ruleset(
                name = response.name,
                target = response.target,
                include = response.conditions
                    .refName
                    .include,
                isActive = response.enforcement == ACTIVE,
                bypassCount = response.bypassActors
                    .size,
                rules = response.rules
                    .map { rule -> toRule(rule) },
            ),
        )
    }

    // Тип, которого стандарт не знает, — Other: он отличается от эталона, и ruleset перезаписывается.
    private fun toRule(rule: RulesetRuleDto): RulesetRule {
        val parameters = rule.parameters
        return when (rule.type) {
            RulesetRule.DELETION -> RulesetRule.Deletion

            RulesetRule.NON_FAST_FORWARD -> RulesetRule.NonFastForward

            RulesetRule.UPDATE -> RulesetRule.Update

            RulesetRule.PULL_REQUEST -> RulesetRule.PullRequest(
                requiredApprovals = parameters?.requiredApprovals,
                shouldDismissStaleReviews = parameters?.shouldDismissStaleReviews,
                isCodeOwnerReviewRequired = parameters?.isCodeOwnerReviewRequired,
                isLastPushApprovalRequired = parameters?.isLastPushApprovalRequired,
                isThreadResolutionRequired = parameters?.isThreadResolutionRequired,
                mergeMethods = parameters?.mergeMethods,
            )

            RulesetRule.REQUIRED_STATUS_CHECKS -> RulesetRule.RequiredChecks(
                isStrict = parameters?.isStrict,
                contexts = parameters?.statusChecks
                    ?.map { check -> check.context },
                isSkippedOnCreate = parameters?.isSkippedOnCreate,
            )

            else -> RulesetRule.Other(type = rule.type)
        }
    }

    // Нет ветки dev — прогонов нет: check-runs по несуществующей ветке GitHub отвечает 422.
    private fun hasDevCheckRun(): Boolean {
        if (gitHub.findOrNull(listOf(API, DEV_BRANCH)) == null) return false
        return countTotal(CHECK_RUNS) > 0
    }

    private fun countTotal(path: String): Int {
        return GitHubJson.decode(serializer<TotalCountResponse>(), gitHub.read(listOf(API, path)))
            .totalCount
    }

    // Нет эталона в установке — установка неполная, не читается — сбой с причиной, как в FileFacts: решать по
    // неполным фактам нельзя.
    private fun readLabelsTemplate(): String {
        val file = launch.pluginRoot
            .resolve(LABELS_TEMPLATE)
        if (file.notExists()) throw TaskError.Failure(message = "$LABELS_TEMPLATE: $NOT_INSTALLED")
        return try {
            file.readText()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$file: не прочитан — проверьте права", cause = error)
        }
    }

    // Описания нет — GitHub присылает null; эталон без описания не бывает, а пустая строка сравнивается как раньше.
    private fun toLabel(label: LabelDto): Label {
        return Label(
            name = label.name,
            color = label.color,
            description = label.description
                .orEmpty(),
        )
    }

    // Хватает одной задачи (per_page=1); поля задачи не нужны — массив разбирается деревом, без DTO.
    private fun isLabelUsed(name: String): Boolean {
        val path = "$REPOSITORY/issues?state=all&per_page=1&labels=${encodeUrlPart(name)}"
        return GitHubJson.decode(serializer<JsonArray>(), gitHub.read(listOf(API, path)))
            .isNotEmpty()
    }
}
