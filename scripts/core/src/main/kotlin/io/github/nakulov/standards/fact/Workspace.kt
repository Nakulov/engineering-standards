package io.github.nakulov.standards.fact

/**
 * Рабочая папка: [root] — корень текущей копии, [mainRoot] — основной папки проекта, [commonDir] — общий `.git`;
 * [currentBranch] — пустая строка на отсоединённом HEAD; [worktrees] — папки всех копий репозитория.
 */
data class Workspace(
    val root: String,
    val mainRoot: String,
    val commonDir: String,
    val isWorktree: Boolean,
    val isClean: Boolean,
    val changes: List<String>,
    val currentBranch: String,
    val worktrees: List<String>,
)
