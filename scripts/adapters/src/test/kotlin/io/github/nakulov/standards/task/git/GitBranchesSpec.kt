package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.shell.ShellResult
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GitBranchesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val branches = GitBranches(command)

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "новая ветка от базы без отслеживания",
            arg2 = { git: GitBranches -> git.createBranch(name = "task/1-x", base = "origin/dev") },
            arg3 = listOf("switch", "--quiet", "--create", "task/1-x", "--no-track", "origin/dev"),
        ),
        case(
            arg1 = "переключение на ветку",
            arg2 = { git: GitBranches -> git.switchTo(name = "task/1-x") },
            arg3 = listOf("switch", "--quiet", "task/1-x"),
        ),
        case(
            arg1 = "отсоединение на ссылке",
            arg2 = { git: GitBranches -> git.detach(ref = "origin/dev") },
            arg3 = listOf("switch", "--quiet", "--detach", "origin/dev"),
        ),
        case(
            arg1 = "удаление ветки",
            arg2 = { git: GitBranches -> git.deleteBranch(name = "task/1-x") },
            arg3 = listOf("branch", "--quiet", "-D", "task/1-x"),
        ),
        case(
            arg1 = "ветка на коммит",
            arg2 = { git: GitBranches -> git.moveBranch(branch = "long/7-big", commit = "abc123") },
            arg3 = listOf("update-ref", "refs/heads/long/7-big", "abc123"),
        ),
    ) { _, call, args ->
        every { command.read(args) } returns ""
        `when` {
            call(branches)
            then {
                verifySequence { command.read(args) }
            }
        }
    }

    given(name = "dev до origin/dev") {
        every { command.read(args = any()) } returns ""
        `when` {
            branches.updateDev()
            then {
                verifySequence {
                    command.read(args = listOf("switch", "--quiet", "dev"))
                    command.read(args = listOf("merge", "--quiet", "--ff-only", "origin/dev"))
                }
            }
        }
    }

    shouldReturnTest(expected = true) {
        every { command.hasRef(ref = "refs/heads/dev") } returns true
        branches.hasLocalBranch(name = "dev")
    }

    shouldReturnTest(expected = false) {
        every { command.hasRef(ref = "refs/remotes/origin/task/1-x") } returns false
        branches.hasRemoteBranch(name = "task/1-x")
    }

    withGivens(
        nameFn = { given -> "long-ветка из «${given.arg1}»" },
        case(arg1 = listOf(element = "refs/heads/long/7-big"), arg2 = "long/7-big"),
        case(arg1 = listOf(element = "refs/remotes/origin/long/7-big"), arg2 = "long/7-big"),
        case(arg1 = emptyList(), arg2 = null),
    ) { refs, expected ->
        shouldReturnTest(expected) {
            every {
                command.readLines(
                    args = listOf(
                        "for-each-ref",
                        "--format=%(refname)",
                        "refs/heads/long/7-*",
                        "refs/remotes/origin/long/7-*",
                    ),
                )
            } returns refs
            branches.longBranch(issue = 7)
        }
    }

    withGivens(
        nameFn = { given -> "слияние с кодом ${given.arg1}" },
        case(arg1 = 0, arg2 = true),
        case(arg1 = 1, arg2 = false),
    ) { code, expected ->
        shouldReturnTest(expected) {
            every { command.execute(args = listOf("merge", "--quiet", "--no-edit", "origin/dev")) } returns
                ShellResult(code = code, out = "", err = "")
            branches.merge(ref = "origin/dev")
        }
    }
})
