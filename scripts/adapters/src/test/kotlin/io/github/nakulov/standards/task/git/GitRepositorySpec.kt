package io.github.nakulov.standards.task.git

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class GitRepositorySpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val repository = GitRepository(command, fileSystem = Jimfs.newFileSystem(Configuration.unix()))

    withGivens(
        nameFn = { given -> "git-dir ${given.arg1}" },
        case(arg1 = "/repo/.git\n/repo/.git", arg2 = false),
        case(arg1 = "/repo/.git/worktrees/x\n/repo/.git", arg2 = true),
    ) { dirs, expected ->
        shouldReturnTest(expected) {
            every {
                command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-dir", "--git-common-dir"))
            } returns dirs
            repository.isWorktree()
        }
    }

    withGivens(
        nameFn = { given -> "status «${given.arg1}»" },
        case(arg1 = "", arg2 = true),
        case(arg1 = "M a.txt", arg2 = false),
    ) { status, expected ->
        shouldReturnTest(expected) {
            every { command.read(args = listOf("status", "--porcelain")) } returns status
            repository.isClean()
        }
    }

    shouldReturnTest(expected = "/repo") {
        every { command.read(args = listOf("rev-parse", "--show-toplevel")) } returns "/repo"
        repository.root()
    }

    shouldReturnTest(expected = "task/1-x") {
        every { command.read(args = listOf("branch", "--show-current")) } returns "task/1-x"
        repository.currentBranch()
    }

    shouldReturnTest(expected = "/repo/.git") {
        every { command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir")) } returns
            "/repo/.git"
        repository.commonDir()
    }

    shouldReturnTest(expected = "/repo") {
        every { command.read(args = listOf("rev-parse", "--path-format=absolute", "--git-common-dir")) } returns
            "/repo/.git"
        repository.mainRoot()
    }

    shouldReturnTest(expected = true) {
        every { command.hasRef(ref = "HEAD") } returns true
        repository.hasCommits()
    }

    shouldReturnTest(expected = listOf(element = "plans/p.md")) {
        every {
            command.readLines(args = listOf("diff", "--name-only", "--diff-filter=A", "origin/dev...HEAD"))
        } returns listOf(element = "plans/p.md")
        repository.addedPaths(base = "origin/dev")
    }

    shouldReturnTest(
        expected = listOf(element = "plans/p.md"),
        options = TestOptions(name = "добавленные файлы ветки: origin/task/13-final"),
    ) {
        every {
            command.readLines(
                args = listOf(
                    "diff",
                    "--name-only",
                    "--diff-filter=A",
                    "origin/dev...origin/task/13-final",
                ),
            )
        } returns listOf(element = "plans/p.md")
        repository.addedPathsIn(branch = "origin/task/13-final", base = "origin/dev")
    }

    shouldReturnTest(expected = listOf(element = "src/a.py")) {
        every { command.readLines(args = listOf("ls-files", "--", "*.py")) } returns
            listOf(element = "src/a.py")
        repository.trackedPaths(pattern = "*.py")
    }
})
