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
        every { mainRoot() } returns MAIN_ROOT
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
            arg2 = { git: GitWorktrees -> git.addWorktree(path = PLAN_COPY, ref = "origin/task/1-x") },
            arg3 = listOf("worktree", "add", "--quiet", "--detach", PLAN_COPY, "origin/task/1-x"),
        ),
        case(
            arg1 = "удаление копии",
            arg2 = { git: GitWorktrees -> git.removeWorktree(path = PLAN_COPY) },
            arg3 = listOf("worktree", "remove", "--force", PLAN_COPY),
        ),
        case(
            arg1 = "копия на новой ветке",
            arg2 = { git: GitWorktrees ->
                git.addBranchWorktree(path = TASK_COPY, name = TASK_BRANCH, base = "origin/dev")
            },
            arg3 = listOf(
                "worktree",
                "add",
                "--quiet",
                "--no-track",
                "-b",
                TASK_BRANCH,
                TASK_COPY,
                "origin/dev",
            ),
        ),
        case(
            arg1 = "копия на существующей ветке",
            arg2 = { git: GitWorktrees -> git.addWorktreeOn(path = TASK_COPY, name = TASK_BRANCH) },
            arg3 = listOf("worktree", "add", "--quiet", TASK_COPY, TASK_BRANCH),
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
        every { command.readIn(path = TASK_COPY, args = makeSwitchArgs()) } returns ""
        `when` {
            worktrees.switchIn(path = TASK_COPY, name = LONG_BRANCH)
            then {
                verifySequence { command.readIn(path = TASK_COPY, args = makeSwitchArgs()) }
            }
        }
    }

    withGivens(
        nameFn = { given -> "открыта ли ${given.arg1}" },
        case(arg1 = TASK_BRANCH, arg2 = TASK_COPY),
        case(arg1 = "dev", arg2 = MAIN_ROOT),
        case(arg1 = "task/9-none", arg2 = null),
    ) { branch, expected ->
        shouldReturnTest(expected) {
            every { command.read(args = makeWorktreeListArgs()) } returns WORKTREE_LIST
            worktrees.openedAt(branch)
        }
    }

    shouldReturnTest(expected = listOf(MAIN_ROOT, TASK_COPY)) {
        every { command.read(args = makeWorktreeListArgs()) } returns WORKTREE_LIST
        worktrees.worktrees()
    }

    shouldReturnTest(expected = TASK_COPY) {
        worktrees.copyPath(slug = "x")
    }

    shouldReturnTest(expected = TASK_HEAD) {
        every { command.readIn(path = TASK_COPY, args = listOf("rev-parse", "HEAD")) } returns TASK_HEAD
        worktrees.head(path = TASK_COPY)
    }

    shouldReturnTest(expected = listOf(element = INCLUDED_FILE)) {
        every {
            command.readLinesIn(path = INCLUDE_COPY, args = makeIgnoredByListArgs())
        } returns listOf(INCLUDED_FILE, IGNORED_FILE)
        every {
            command.readLinesIn(
                path = INCLUDE_COPY,
                args = listOf(
                    "ls-files",
                    "--others",
                    "--ignored",
                    "--exclude-standard",
                    "--",
                    INCLUDED_FILE,
                    IGNORED_FILE,
                ),
            )
        } returns listOf(element = INCLUDED_FILE)
        worktrees.includedPaths(path = INCLUDE_COPY, listFile = INCLUDE_LIST_FILE)
    }

    shouldReturnTest(expected = emptyList<String>()) {
        every { command.readLinesIn(path = INCLUDE_COPY, args = makeIgnoredByListArgs()) } returns emptyList()
        worktrees.includedPaths(path = INCLUDE_COPY, listFile = INCLUDE_LIST_FILE)
    }
})
