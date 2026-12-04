package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.Ruleset

/** Ruleset, который уже есть в репозитории: [id] — для перезаписи. */
data class ExistingRuleset(
    val id: Long,
    val ruleset: Ruleset,
)
