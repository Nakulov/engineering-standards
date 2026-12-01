package io.github.nakulov.standards.task.git

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GitWorktreesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val repository = mockk<GitRepository> {
        every { mainRoot() } returns "/repo"
    }
    val worktrees = GitWorktrees(
        command,
        repository,
        fileSystem = Jimfs.newFileSystem(Configuration.unix()),
    )

    withGivens(
        nameFn = { given -> given.arg1 },
        case(
            arg1 = "временная копия без ветки",
            arg2 = { git: GitWorktrees -> git.addWorktree(path = "/tmp/plan", ref = "origin/task/1-x") },
            arg3 = listOf("worktree", "add", "--quiet", "--detach", "/tmp/plan", "origin/task/1-x"),
        ),
        case(
            arg1 = "удаление копии",
            arg2 = { git: GitWorktrees -> git.removeWorktree(path = "/tmp/plan") },
            arg3 = listOf("worktree", "remove", "--force", "/tmp/plan"),
        ),
        case(
            arg1 = "копия на новой ветке",
            arg2 = { git: GitWorktrees ->
                git.addBranchWorktree(path = "/repo/.worktrees/x", name = "task/1-x", base = "origin/dev")
            },
            arg3 = listOf(
                "worktree",
                "add",
                "--quiet",
                "--no-track",
                "-b",
                "task/1-x",
                "/repo/.worktrees/x",
                "origin/dev",
            ),
        ),
        case(
            arg1 = "копия на существующей ветке",
            arg2 = { git: GitWorktrees -> git.addWorktreeOn(path = "/repo/.worktrees/x", name = "task/1-x") },
            arg3 = listOf("worktree", "add", "--quiet", "/repo/.worktrees/x", "task/1-x"),
        ),
    ) { _, call, args ->
        every { command.read(args) } returns ""
        `when` {
            call(worktrees)
            then {
                verifySequence { command.read(args) }
            }
        }
    }

    given(name = "копия на ветку") {
        every {
            command.readIn(path = "/repo/.worktrees/x", args = listOf("switch", "--quiet", "long/7-big"))
        } returns ""
        `when` {
            worktrees.switchIn(path = "/repo/.worktrees/x", name = "long/7-big")
            then {
                verifySequence {
                    command.readIn(path = "/repo/.worktrees/x", args = listOf("switch", "--quiet", "long/7-big"))
                }
            }
        }
    }

    withGivens(
        nameFn = { given -> "открыта ли ${given.arg1}" },
        case(arg1 = "task/1-x", arg2 = "/repo/.worktrees/x"),
        case(arg1 = "dev", arg2 = "/repo"),
        case(arg1 = "task/9-none", arg2 = null),
    ) { branch, expected ->
        shouldReturnTest(expected) {
            every { command.read(args = listOf("worktree", "list", "--porcelain")) } returns WORKTREE_LIST
            worktrees.openedAt(branch)
        }
    }

    shouldReturnTest(expected = listOf("/repo", "/repo/.worktrees/x")) {
        every { command.read(args = listOf("worktree", "list", "--porcelain")) } returns WORKTREE_LIST
        worktrees.worktrees()
    }

    shouldReturnTest(expected = "/repo/.worktrees/x") {
        worktrees.copyPath(slug = "x")
    }

    shouldReturnTest(expected = "def456") {
        every { command.readIn(path = "/repo/.worktrees/x", args = listOf("rev-parse", "HEAD")) } returns "def456"
        worktrees.head(path = "/repo/.worktrees/x")
    }

    shouldReturnTest(expected = listOf(element = "local.properties")) {
        every {
            command.readLinesIn(
                path = "/copy",
                args = listOf("ls-files", "--others", "--ignored", "--exclude-from=/repo/.worktreeinclude"),
            )
        } returns listOf("local.properties", "build/out.txt")
        every {
            command.readLinesIn(
                path = "/copy",
                args = listOf(
                    "ls-files",
                    "--others",
                    "--ignored",
                    "--exclude-standard",
                    "--",
                    "local.properties",
                    "build/out.txt",
                ),
            )
        } returns listOf(element = "local.properties")
        worktrees.includedPaths(path = "/copy", listFile = "/repo/.worktreeinclude")
    }

    shouldReturnTest(expected = emptyList<String>()) {
        every {
            command.readLinesIn(
                path = "/copy",
                args = listOf("ls-files", "--others", "--ignored", "--exclude-from=/repo/.worktreeinclude"),
            )
        } returns emptyList()
        worktrees.includedPaths(path = "/copy", listFile = "/repo/.worktreeinclude")
    }
})
