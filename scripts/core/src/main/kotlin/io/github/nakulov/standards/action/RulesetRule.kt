package io.github.nakulov.standards.action

/**
 * Правило ruleset'а GitHub; [type] — тип правила в API. Параметр, которого GitHub не прислал, — `null`: такое правило
 * отличается от эталона. Тип, которого стандарт не знает, — [Other].
 */
sealed interface RulesetRule {

    companion object {

        const val DELETION = "deletion"
        const val NON_FAST_FORWARD = "non_fast_forward"
        const val UPDATE = "update"
        const val PULL_REQUEST = "pull_request"
        const val REQUIRED_STATUS_CHECKS = "required_status_checks"
    }

    val type: String

    data object Deletion : RulesetRule {

        override val type: String = DELETION
    }

    data object NonFastForward : RulesetRule {

        override val type: String = NON_FAST_FORWARD
    }

    data object Update : RulesetRule {

        override val type: String = UPDATE
    }

    /**
     * Правило `pull_request`: [requiredApprovals] — сколько одобрений нужно для слияния, [mergeMethods] — разрешённые
     * способы слияния.
     */
    data class PullRequest(
        val requiredApprovals: Int? = null,
        val shouldDismissStaleReviews: Boolean? = null,
        val isCodeOwnerReviewRequired: Boolean? = null,
        val isLastPushApprovalRequired: Boolean? = null,
        val isThreadResolutionRequired: Boolean? = null,
        val mergeMethods: List<String>? = null,
    ) : RulesetRule {

        override val type: String = PULL_REQUEST
    }

    /**
     * Правило `required_status_checks`: [contexts] — имена обязательных проверок, [isStrict] — ветка PR свежая,
     * [isSkippedOnCreate] — проверка не действует при создании ветки.
     */
    data class RequiredChecks(
        val isStrict: Boolean? = null,
        val contexts: List<String>? = null,
        val isSkippedOnCreate: Boolean? = null,
    ) : RulesetRule {

        override val type: String = REQUIRED_STATUS_CHECKS
    }

    /** Правило типа [type], которого стандарт не знает: в эталоне его нет, ruleset с ним отличается. */
    data class Other(
        override val type: String,
    ) : RulesetRule
}
