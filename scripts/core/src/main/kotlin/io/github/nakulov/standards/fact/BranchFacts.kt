package io.github.nakulov.standards.fact

/**
 * Ветка [name] после `git fetch`: есть ли локальная и в origin; [sync] — положение локальной относительно origin,
 * `null` — сравнивать не с чем: одной из копий нет; [base] — ветка, от которой начата; [openedAt] — папка копии,
 * где ветка открыта.
 */
data class BranchFacts(
    val name: String,
    val hasLocal: Boolean,
    val hasRemote: Boolean,
    val sync: Sync? = null,
    val base: String? = null,
    val openedAt: String? = null,
)
