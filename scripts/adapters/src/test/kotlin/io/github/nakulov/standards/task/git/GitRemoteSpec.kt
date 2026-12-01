package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GitRemoteSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val remote = GitRemote(command)

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "свежий origin",
            arg2 = { git: GitRemote -> git.fetch() },
            arg3 = listOf("fetch", "--prune", "origin"),
        ),
        case(
            arg1 = "ветка в origin с отслеживанием",
            arg2 = { git: GitRemote -> git.push(name = REMOTE_TASK_BRANCH) },
            arg3 = listOf("push", "--quiet", "--set-upstream", "origin", REMOTE_TASK_BRANCH),
        ),
        case(
            arg1 = "удаление ветки в origin",
            arg2 = { git: GitRemote -> git.deleteRemoteBranch(name = REMOTE_LONG_BRANCH) },
            arg3 = listOf("push", "--quiet", "origin", "--delete", REMOTE_LONG_BRANCH),
        ),
        case(
            arg1 = "перемотка открытой ветки",
            arg2 = { git: GitRemote -> git.fastForward(name = "dev") },
            arg3 = listOf("merge", "--quiet", "--ff-only", "origin/dev"),
        ),
    ) { _, call, args ->
        every { command.read(args) } returns ""
        `when` {
            call(remote)
            then {
                verifySequence { command.read(args) }
            }
        }
    }

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "коммит копии в ветку origin",
            arg2 = { git: GitRemote -> git.pushHead(path = REMOTE_COPY, branch = REMOTE_TASK_BRANCH) },
            arg3 = listOf("push", "--quiet", "origin", "HEAD:refs/heads/task/1-x"),
        ),
        case(
            arg1 = "перемотка в копии",
            arg2 = { git: GitRemote -> git.fastForwardIn(path = REMOTE_COPY, name = REMOTE_LONG_BRANCH) },
            arg3 = listOf("merge", "--quiet", "--ff-only", "origin/long/7-big"),
        ),
    ) { _, call, args ->
        every { command.readIn(path = REMOTE_COPY, args) } returns ""
        `when` {
            call(remote)
            then {
                verifySequence { command.readIn(path = REMOTE_COPY, args) }
            }
        }
    }
})
