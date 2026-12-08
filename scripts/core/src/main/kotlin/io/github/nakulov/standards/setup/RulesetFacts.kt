package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.GitHubAction.RepositorySetupAction
import io.github.nakulov.standards.action.Ruleset
import io.github.nakulov.standards.action.RulesetRule

private const val AREA = "защита"
private const val DEV = "standards/dev"
private const val LONG = "standards/long"
private const val TAGS = "standards/tags"
private const val BRANCH = "branch"
private const val UNAVAILABLE_TEXT = "приватный репозиторий на бесплатном плане — защиты веток и тегов нет"
private const val NO_CI_TEXT = "обязательной проверки нет: CI не настроен"
private const val MISSING_RUN_TEXT = "workflow есть, а прогона ${RulesetFacts.REQUIRED_CHECK} на " +
    "${InitialBranchFacts.DEV} нет — обязательная проверка должна называться ${RulesetFacts.REQUIRED_CHECK}"
private const val LONG_PATTERN = "long/**"
private const val LONG_SAMPLE = "long/1-x"
private const val NOT_CHECKED_TEXT = "запуск для PR в $LONG_PATTERN не проверен"
private const val NO_LONG_TRIGGER_TEXT = "$LONG ждёт ${RulesetFacts.REQUIRED_CHECK}, а workflow с " +
    "${RulesetFacts.REQUIRED_CHECK} не запускается для PR в $LONG_PATTERN — добавьте $LONG_PATTERN в " +
    "on.pull_request.branches"
private const val NOT_ACTIONS_TEXT = "${RulesetFacts.REQUIRED_CHECK} не из workflow GitHub Actions на " +
    "${InitialBranchFacts.DEV} — $NOT_CHECKED_TEXT"
private const val UNSUPPORTED_PATTERN_TEXT = "фильтр веток workflow с ${RulesetFacts.REQUIRED_CHECK} — шаблон с " +
    "!, ?, + или [] — $NOT_CHECKED_TEXT"
private const val UNPARSED_TEXT = "YAML не разобран — запуск ${RulesetFacts.REQUIRED_CHECK} для PR в " +
    "$LONG_PATTERN по нему не проверен"
private val PULL_REQUEST = RulesetRule.PullRequest(
    requiredApprovals = 0,
    shouldDismissStaleReviews = false,
    isCodeOwnerReviewRequired = false,
    isLastPushApprovalRequired = false,
    isThreadResolutionRequired = true,
    mergeMethods = listOf(element = "squash"),
)

// dev — явно false: так GitHub отдаёт ruleset'ы, созданные без параметра, и standards/dev проектов не перезаписывается.
private val DEV_REQUIRED_CHECKS = RulesetRule.RequiredChecks(
    isStrict = true,
    contexts = listOf(RulesetFacts.REQUIRED_CHECK),
    isSkippedOnCreate = false,
)

// task plan --long пушит новую ветку сразу с коммитом плана, который check ещё не прогнал: проверка при создании
// отклонила бы пуш. Слияние в long-ветку по-прежнему только через PR с check.
private val LONG_REQUIRED_CHECKS = RulesetRule.RequiredChecks(
    isStrict = true,
    contexts = listOf(RulesetFacts.REQUIRED_CHECK),
    isSkippedOnCreate = true,
)

/**
 * Защита ruleset'ами: `dev`, long-ветки `long/…`, теги `v…`. Ruleset задаётся шаблоном имени и существует до
 * появления ветки; защита тегов есть только у ruleset'ов. [Unavailable] — приватный репозиторий на бесплатном плане.
 */
sealed interface RulesetFacts {

    companion object {

        /** Имя обязательной проверки: её прогон на `dev` включает правило `required_status_checks` в эталоны. */
        const val REQUIRED_CHECK = "check"

        /** Имена ruleset'ов стандарта: подробности сборщик читает только для них. */
        val STANDARD_NAMES: Set<String> = setOf(DEV, LONG, TAGS)
    }

    data object Unavailable : RulesetFacts

    /**
     * [rulesets] — ruleset'ы стандарта, которые уже есть; [foreignNames] — имена прочих; [hasWorkflows] собирается,
     * только когда [hasCheckRun] ложно; [isDevProtected] — на `dev` классическая защита. [unparsedWorkflows] — файлы
     * workflow на `dev` с неразобранным YAML; [checkTriggers] — триггеры PR у workflow с `check`: `null` — такого
     * workflow нет, пустой — PR его не запускают. Оба собираются, только когда [hasCheckRun] истинно.
     */
    data class Available(
        val rulesets: List<ExistingRuleset>,
        val foreignNames: List<String>,
        val hasCheckRun: Boolean,
        val hasWorkflows: Boolean,
        val isDevProtected: Boolean,
        val unparsedWorkflows: List<String> = emptyList(),
        val checkTriggers: List<PullRequestTrigger>? = null,
    ) : RulesetFacts
}

/**
 * Ruleset'ы стандарта: нет — создать, отличаются — перезаписать эталоном; классическая защита `dev` снимается последним
 * действием, после ruleset'ов. Обязательная проверка входит в эталоны `dev` и `long`, только когда её прогон уже есть
 * на `dev`: без CI она повесила бы все PR.
 */
fun RulesetFacts.decideRulesets(): StepResult {
    return when (this) {
        RulesetFacts.Unavailable -> StepResult(
            area = AREA,
            actions = emptyList(),
            messages = listOf(StepMessage(kind = MessageKind.UNAVAILABLE, text = UNAVAILABLE_TEXT)),
        )

        is RulesetFacts.Available -> decideAvailable()
    }
}

private fun RulesetFacts.Available.decideAvailable(): StepResult {
    val syncActions = createStandardRulesets(hasCheckRun)
        .mapNotNull { standard -> decideRuleset(standard) }
    val protectionActions = if (isDevProtected) {
        listOf(RepositorySetupAction.DeleteBranchProtection(branch = InitialBranchFacts.DEV))
    } else {
        emptyList()
    }
    val foreignMessages = foreignNames.map { name ->
        StepMessage(kind = MessageKind.NOTE, text = "ruleset вне стандарта: $name")
    }
    return StepResult(
        area = AREA,
        actions = syncActions + protectionActions,
        messages = decideRequiredCheck() + foreignMessages,
    )
}

private fun RulesetFacts.Available.decideRuleset(standard: Ruleset): RepositorySetupAction? {
    val existing = rulesets.find { (_, ruleset) -> ruleset.name == standard.name }
        ?: return RepositorySetupAction.CreateRuleset(ruleset = standard)
    val differing = findDifferences(actual = existing.ruleset, standard = standard)
    return if (differing.isEmpty()) {
        null
    } else {
        RepositorySetupAction.UpdateRuleset(
            id = existing.id,
            ruleset = standard,
            differing = differing,
        )
    }
}

// Поля — именами API; правила — по типу целиком: другой параметр, нет правила или лишний тип — отличие.
private fun findDifferences(actual: Ruleset, standard: Ruleset): List<String> {
    val isFieldSame = mapOf(
        "target" to (actual.target == standard.target),
        "include" to (actual.include == standard.include),
        "enforcement" to (actual.isActive == standard.isActive),
        "bypass_actors" to (actual.bypassCount == standard.bypassCount),
    )
    val actualRules = actual.rules
        .associateBy { rule -> rule.type }
    val standardRules = standard.rules
        .associateBy { rule -> rule.type }
    val differingFields = isFieldSame.filterValues { isSame -> !isSame }
        .keys
        .toList()
    val differingRules = (standardRules.keys + actualRules.keys)
        .filter { type -> actualRules[type] != standardRules[type] }
    return differingFields + differingRules
}

private fun RulesetFacts.Available.decideRequiredCheck(): List<StepMessage> {
    if (hasCheckRun) return decideLongTrigger()
    val message = if (hasWorkflows) {
        StepMessage(kind = MessageKind.DEVIATION, text = MISSING_RUN_TEXT)
    } else {
        StepMessage(kind = MessageKind.WAITING_CI, text = NO_CI_TEXT)
    }
    return listOf(element = message)
}

// Эталон long требует check и у PR блока — запустит ли его workflow, видно по триггерам. Битый файл решение не
// роняет: оно — по остальным, файл — заметкой; «не найден» при битых файлах неверно — только они.
private fun RulesetFacts.Available.decideLongTrigger(): List<StepMessage> {
    val unparsedMessages = unparsedWorkflows.map { file ->
        StepMessage(kind = MessageKind.NOTE, text = "$file: $UNPARSED_TEXT")
    }
    val triggers = checkTriggers ?: return unparsedMessages.ifEmpty {
        listOf(element = StepMessage(kind = MessageKind.NOTE, text = NOT_ACTIONS_TEXT))
    }
    return listOfNotNull(decideTriggers(triggers)) + unparsedMessages
}

// Неподдерживаемый шаблон — не отклонение: по нему long может и запускаться.
private fun decideTriggers(triggers: List<PullRequestTrigger>): StepMessage? {
    val (unsupported, supported) = triggers.partition { trigger -> trigger.hasUnsupportedPattern() }
    return when {
        supported.any { trigger -> trigger.canRunFor(LONG_SAMPLE) } -> null
        unsupported.isNotEmpty() -> StepMessage(kind = MessageKind.NOTE, text = UNSUPPORTED_PATTERN_TEXT)
        else -> StepMessage(kind = MessageKind.DEVIATION, text = NO_LONG_TRIGGER_TEXT)
    }
}

private fun createStandardRulesets(hasCheckRun: Boolean): List<Ruleset> {
    val devChecks = if (hasCheckRun) listOf(DEV_REQUIRED_CHECKS) else emptyList()
    val longChecks = if (hasCheckRun) listOf(LONG_REQUIRED_CHECKS) else emptyList()
    val devRules = listOf(
        RulesetRule.Deletion,
        RulesetRule.NonFastForward,
        PULL_REQUEST,
    )
    val tagsRules = listOf(
        RulesetRule.Deletion,
        RulesetRule.Update,
        RulesetRule.NonFastForward,
    )
    return listOf(
        createActiveRuleset(
            name = DEV,
            target = BRANCH,
            include = "refs/heads/${InitialBranchFacts.DEV}",
            rules = devRules + devChecks,
        ),
        createActiveRuleset(
            name = LONG,
            target = BRANCH,
            include = "refs/heads/$LONG_PATTERN",
            rules = listOf(RulesetRule.NonFastForward, PULL_REQUEST) + longChecks,
        ),
        createActiveRuleset(
            name = TAGS,
            target = "tag",
            include = "refs/tags/v*",
            rules = tagsRules,
        ),
    )
}

// Ruleset стандарта действует всегда и обходов не допускает.
private fun createActiveRuleset(
    name: String,
    target: String,
    include: String,
    rules: List<RulesetRule>,
): Ruleset {
    return Ruleset(
        name = name,
        target = target,
        include = listOf(include),
        isActive = true,
        bypassCount = 0,
        rules = rules,
    )
}
