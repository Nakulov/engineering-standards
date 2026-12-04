package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import jakarta.inject.Inject

/** Выполнение действий области локального git. Новый тип [GitAction] — ветка здесь и случай в спеке. */
class GitActionHandler
@Inject constructor(
    private val commits: GitCommits,
    private val remote: GitRemote,
) {

    fun perform(action: GitAction) {
        when (action) {
            is GitAction.CommitFirst -> commits.firstCommit(
                action.branch,
                action.message,
                action.paths,
            )

            is GitAction.PushBranch -> remote.push(action.branch)
        }
    }
}
