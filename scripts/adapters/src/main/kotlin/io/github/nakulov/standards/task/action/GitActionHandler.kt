package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitTags
import jakarta.inject.Inject

/**
 * Выполнение действий области локального git. Новый тип [GitAction] — ветка здесь и случай в спеке; план в ветку
 * задачи — в [SavePlanHandler], планы из ветки — в [ArchivePlansHandler], тег выпуска — в [GitTags].
 */
class GitActionHandler
@Inject constructor(
    private val commits: GitCommits,
    private val remote: GitRemote,
    private val savePlan: SavePlanHandler,
    private val archivePlans: ArchivePlansHandler,
    private val tags: GitTags,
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

            is GitAction.SavePlan -> savePlan.perform(action)

            is GitAction.ArchivePlans -> archivePlans.perform(action)

            is GitAction.PushReleaseTag -> tags.pushReleaseTag(
                action.tag,
                action.commit,
                action.notesFile,
            )
        }
    }
}
