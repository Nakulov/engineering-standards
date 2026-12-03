package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val commits = mockk<GitCommits>()
    val remote = mockk<GitRemote>()
    val handler = GitActionHandler(commits, remote)

    given(name = "первый коммит") {
        justRun {
            commits.firstCommit(
                GIT_HANDLER_BRANCH,
                GIT_HANDLER_MESSAGE,
                makeGitHandlerPaths(),
            )
        }
        `when` {
            handler.perform(makeGitHandlerFirstCommit())
            then {
                verifySequence {
                    commits.firstCommit(
                        GIT_HANDLER_BRANCH,
                        GIT_HANDLER_MESSAGE,
                        makeGitHandlerPaths(),
                    )
                }
            }
        }
    }

    given(name = "отправка ветки") {
        justRun { remote.push(GIT_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeGitHandlerPush())
            then {
                verifySequence { remote.push(GIT_HANDLER_BRANCH) }
            }
        }
    }
})
