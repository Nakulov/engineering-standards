package io.github.nakulov.standards.fact

/**
 * Копия задачи [path] — `.worktrees/<slug>` основной папки: [isPresent] — папка есть, [isRegistered] — она копия
 * этого репозитория, [hasChanges] — в копии незакоммиченные правки.
 */
data class WorktreeCopy(
    val path: String,
    val isPresent: Boolean,
    val isRegistered: Boolean,
    val hasChanges: Boolean,
)
