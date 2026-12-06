package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitWorktrees
import jakarta.inject.Inject

/**
 * Обработчик области ветки задачи: каждое действие (создать, переключить, влить, перемотать, …) — свой вызов git,
 * с копией — тот же вызов в копии; уход с ветки — после свежего `origin`.
 * Сбой git идёт дальше без обёртки, кроме конфликта слияния — это отказ.
 */
class BranchActionHandler
@Inject constructor(
    private val branches: GitBranches,
    private val worktrees: GitWorktrees,
    private val remote: GitRemote,
    private val branchBase: GitBranchBase,
) {

    fun perform(action: BranchAction) {
        when (action) {
            is BranchAction.CreateBranch -> addBranch(action)
            is BranchAction.SwitchBranch -> branches.switchTo(action.branch)
            is BranchAction.MergeInto -> mergeInto(action)
            is BranchAction.FastForward -> fastForward(action)
            is BranchAction.AddCopy -> worktrees.addWorktreeOn(action.copy, action.branch)
            is BranchAction.SwitchCopy -> worktrees.switchIn(action.copy, action.branch)
            is BranchAction.SetBase -> branchBase.setBase(action.branch, action.base)
            BranchAction.UpdateDev -> updateDev()
            BranchAction.DetachCopy -> detachCopy()
            is BranchAction.DeleteBranch -> branches.deleteBranch(action.branch)
            is BranchAction.DeleteRemoteBranch -> remote.deleteRemoteBranch(action.branch)
            is BranchAction.RemoveCopy -> worktrees.removeWorktree(action.copy)
        }
    }

    private fun addBranch(action: BranchAction.CreateBranch) {
        val copy = action.copy
        if (copy == null) {
            branches.createBranch(action.branch, action.base)
        } else {
            worktrees.addBranchWorktree(
                copy,
                action.branch,
                action.base,
            )
        }
    }

    // Конфликт — отказ (код 1): процесс не пускает, программа не сломалась; слияние остаётся пользователю.
    private fun mergeInto(action: BranchAction.MergeInto) {
        if (branches.merge(action.ref)) return
        throw TaskError.Refusal(
            message = "слияние ${action.ref} в ${action.branch} не прошло — разрешите конфликт и закоммитьте " +
                "или проверьте, что ${action.ref} существует; затем повторите команду",
        )
    }

    private fun fastForward(action: BranchAction.FastForward) {
        val copy = action.copy
        if (copy == null) {
            remote.fastForward(action.branch)
        } else {
            remote.fastForwardIn(copy, action.branch)
        }
    }

    // Свежий origin — до ухода с ветки: после слияния PR локальная origin/dev отстаёт.
    private fun updateDev() {
        remote.fetch()
        branches.updateDev()
    }

    private fun detachCopy() {
        remote.fetch()
        branches.detach(BranchAction.DEV_BASE)
    }
}
