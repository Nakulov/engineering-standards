package io.github.nakulov.standards.fact

/**
 * Ветка [name] после `git fetch`: есть ли локальная и в origin, слита ли, расходится ли локальная с origin;
 * [base] — ветка, от которой начата; [openedAt] — папка копии, где ветка открыта.
 */
data class BranchFacts(
    val name: String,
    val hasLocal: Boolean,
    val hasRemote: Boolean,
    val isMerged: Boolean,
    val isDiverged: Boolean,
    val base: String? = null,
    val openedAt: String? = null,
)
