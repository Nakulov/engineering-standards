package io.github.nakulov.standards.task.git

import jakarta.inject.Inject

private const val ORIGIN = "origin"
private const val QUIET = "--quiet"

/**
 * Обмен с `origin`: получить, отправить, удалить ветку, перемотать до `origin`.
 */
class GitRemote
@Inject constructor(
    private val command: GitCommand,
) {

    /** Свежий `origin` — база веток всегда `origin/dev`, а не локальный `dev`. */
    fun fetch() {
        command.read(args = listOf("fetch", "--prune", ORIGIN))
    }

    /** Отправка ветки в `origin` с отслеживанием. */
    fun push(name: String) {
        command.read(args = listOf("push", QUIET, "--set-upstream", ORIGIN, name))
    }

    /** Удаление ветки в `origin`: long-ветку после итогового PR из `task/<N>-final`. */
    fun deleteRemoteBranch(name: String) {
        command.read(args = listOf("push", QUIET, ORIGIN, "--delete", name))
    }

    /** Коммит worktree [path] — в ветку [branch] в `origin`, без локальной ветки. */
    fun pushHead(path: String, branch: String) {
        command.readIn(path, args = listOf("push", QUIET, ORIGIN, "HEAD:refs/heads/$branch"))
    }

    /**
     * Открытая ветка [name] — до `origin/[name]`, только перемоткой: обновляются и ссылка, и файлы. Отставание
     * проверяет вызывающий; не перематывается — ошибка `git`.
     */
    fun fastForward(name: String) {
        command.read(args = listOf("merge", QUIET, "--ff-only", "$ORIGIN/$name"))
    }

    /** [fastForward] в копии [path]: ветка открыта там, а не в текущей папке. */
    fun fastForwardIn(path: String, name: String) {
        command.readIn(path, args = listOf("merge", QUIET, "--ff-only", "$ORIGIN/$name"))
    }
}
