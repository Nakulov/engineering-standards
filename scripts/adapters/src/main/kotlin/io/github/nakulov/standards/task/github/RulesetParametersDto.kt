package io.github.nakulov.standards.task.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Параметры правил `pull_request` и `required_status_checks` одним DTO: у правила заполнены только свои, остальные —
 * `null` и в тело не пишутся (`encodeDefaults` у [GitHubJson.format] выключен). Параметр, которого GitHub не прислал,
 * — `null`: правило с ним отличается от эталона.
 */
@Serializable
data class RulesetParametersDto(
    @SerialName("required_approving_review_count")
    val requiredApprovals: Int? = null,
    @SerialName("dismiss_stale_reviews_on_push")
    val shouldDismissStaleReviews: Boolean? = null,
    @SerialName("require_code_owner_review")
    val isCodeOwnerReviewRequired: Boolean? = null,
    @SerialName("require_last_push_approval")
    val isLastPushApprovalRequired: Boolean? = null,
    @SerialName("required_review_thread_resolution")
    val isThreadResolutionRequired: Boolean? = null,
    @SerialName("allowed_merge_methods")
    val mergeMethods: List<String>? = null,
    @SerialName("strict_required_status_checks_policy")
    val isStrict: Boolean? = null,
    @SerialName("required_status_checks")
    val statusChecks: List<StatusCheckDto>? = null,
    @SerialName("do_not_enforce_on_create")
    val isSkippedOnCreate: Boolean? = null,
)
