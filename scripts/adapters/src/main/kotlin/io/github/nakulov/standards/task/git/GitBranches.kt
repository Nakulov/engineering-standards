package io.github.nakulov.standards.task.git

import jakarta.inject.Inject

private const val HEADS = "refs/heads/"
private const val REMOTES = "refs/remotes/origin/"
private const val LONG = "long/"
private const val SWITCH = "switch"
private const val QUIET = "--quiet"

/**
 * Локальные ветки: создать, переключить, удалить, найти long-ветку задачи, слить.
 */
class GitBranches
@Inject constructor(
    private val command: GitCommand,
) {

    fun hasLocalBranch(name: String): Boolean {
        return command.hasRef(ref = "$HEADS$name")
    }

    fun hasRemoteBranch(name: String): Boolean {
        return command.hasRef(ref = "$REMOTES$name")
    }

    /** Новая ветка от [base] без отслеживания: `push -u` при PR задаст её `origin`. */
    fun createBranch(name: String, base: String) {
        command.read(args = listOf(SWITCH, QUIET, "--create", name, "--no-track", base))
    }

    /** Переключение на существующую ветку; есть только в `origin` — создаётся локальная с отслеживанием. */
    fun switchTo(name: String) {
        command.read(args = listOf(SWITCH, QUIET, name))
    }

    /** Отсоединиться на [ref] — так worktree уходит со своей ветки, не трогая `dev`. */
    fun detach(ref: String) {
        command.read(args = listOf(SWITCH, QUIET, "--detach", ref))
    }

    /** `dev` основного клона — до `origin/dev`, только перемоткой. */
    fun updateDev() {
        command.read(args = listOf(SWITCH, QUIET, "dev"))
        command.read(args = listOf("merge", QUIET, "--ff-only", "origin/dev"))
    }

    /** Удаление с `-D`: после squash ветка не считается слитой, слияние PR проверяет вызывающий. */
    fun deleteBranch(name: String) {
        command.read(args = listOf("branch", QUIET, "-D", name))
    }

    /**
     * Локальная ветка — на [commit] (хеш или ссылка); вызывающий проверил, что это перемотка и ветка нигде не
     * открыта.
     */
    fun moveBranch(branch: String, commit: String) {
        command.read(args = listOf("update-ref", "$HEADS$branch", commit))
    }

    /**
     * Long-ветка задачи [issue] — локальная или только в `origin`; нет — `null`. Нужна `task final` и `task done` из
     * ветки итогового PR `task/<N>-final`.
     */
    fun longBranch(issue: Int): String? {
        val refs = listOf("$HEADS$LONG$issue-*", "$REMOTES$LONG$issue-*")
        return command.readLines(args = listOf("for-each-ref", "--format=%(refname)") + refs)
            .map { line ->
                line.removePrefix(prefix = HEADS)
                    .removePrefix(prefix = REMOTES)
            }
            .firstOrNull()
    }

    /** Слияние [ref] в текущую ветку; не прошло (конфликт) — `false`, незавершённое слияние остаётся пользователю. */
    fun merge(ref: String): Boolean {
        return command.execute(args = listOf("merge", QUIET, "--no-edit", ref)).code == 0
    }
}
