package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.name

private const val TEMP_FOLDER = "task-plan"

/** Выполнение действий области локального git. Новый тип [GitAction] — ветка здесь и случай в спеке. */
class GitActionHandler
@Inject constructor(
    private val commits: GitCommits,
    private val remote: GitRemote,
    private val repository: GitRepository,
    private val worktrees: GitWorktrees,
    private val branches: GitBranches,
    private val fileSystem: FileSystem,
) {

    fun perform(action: GitAction) {
        when (action) {
            is GitAction.CommitFirst -> commits.firstCommit(
                action.branch,
                action.message,
                action.paths,
            )

            is GitAction.PushBranch -> remote.push(action.branch)

            is GitAction.CommitPaths -> commits.commitPaths(action.paths, action.messageFile)

            is GitAction.SavePlan -> savePlan(action)

            is GitAction.ArchivePlans -> archivePlans(action)
        }
    }

    // Копия удаляется и после сбоя коммита или push: повтор команды создаёт её заново на том же месте.
    private fun savePlan(action: GitAction.SavePlan) {
        val temp = "${repository.commonDir()}/$TEMP_FOLDER/${action.slug}"
        worktrees.addWorktree(temp, action.base)
        val commit = try {
            commitPlan(action, temp)
        } catch (error: TaskError.Failure) {
            removeAfterFailure(temp, error)
            throw error
        }
        removeCopy(temp)
        if (action.isMovingLocal) {
            branches.moveBranch(action.branch, commit)
        }
    }

    // Копия осталась — повтор task plan упал бы на addWorktree: сбой с командой удаления.
    private fun removeCopy(temp: String) {
        try {
            worktrees.removeWorktree(temp)
        } catch (error: TaskError.Failure) {
            throw TaskError.Failure(
                message = "копия $temp не удалена — удалите: git worktree remove --force $temp",
                cause = error,
            )
        }
    }

    // Причина — исходный сбой: сбой удаления копии уходит в его suppressed, а не подменяет его.
    private fun removeAfterFailure(temp: String, failure: TaskError.Failure) {
        try {
            removeCopy(temp)
        } catch (error: TaskError.Failure) {
            failure.addSuppressed(error)
        }
    }

    // План не изменился — коммита нет: локальная ветка догоняет базу копии.
    private fun commitPlan(action: GitAction.SavePlan, temp: String): String {
        copyPlan(action.planPath, temp)
        if (!commits.hasChanges(temp)) return action.base
        commits.commitAll(temp, action.message)
        remote.pushHead(temp, action.branch)
        return worktrees.head(temp)
    }

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun copyPlan(planPath: String, temp: String) {
        val source = fileSystem.getPath(repository.root(), planPath)
        val target = fileSystem.getPath(temp, planPath)
        try {
            target.parent
                .createDirectories()
            source.copyTo(target, overwrite = true)
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$source: не скопирован в $temp", cause = error)
        }
    }

    // Копия — до коммита: сбой копирования оставляет план в ветке, повтор task pr копирует заново.
    private fun archivePlans(action: GitAction.ArchivePlans) {
        val root = fileSystem.getPath(repository.root())
        val done = fileSystem.getPath(action.doneFolder)
        action.paths.forEach { path -> copyToDone(root.resolve(path), done) }
        commits.removeAndCommit(action.paths, action.message)
    }

    // IOException — не RuntimeException: без перевода в TaskError она прошла бы мимо TaskLauncher со стектрейсом.
    private fun copyToDone(source: Path, done: Path) {
        try {
            done.createDirectories()
            source.copyTo(done.resolve(source.name), overwrite = true)
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$source: не скопирован в $done", cause = error)
        }
    }
}
