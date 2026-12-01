package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import io.github.nakulov.standards.task.shell.ShellResult
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class GitCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val shell = mockk<Shell>()
    val command = GitCommand(shell)

    shouldReturnTest(expected = REVISION) {
        every { shell.run(command = listOf("git", "rev-parse", "HEAD")) } returns makeRevisionResult()
        command.read(args = makeRevParseArgs())
    }

    shouldReturnTest(expected = REVISION) {
        every { shell.run(command = listOf("git", "-C", WORKTREE_PATH, "rev-parse", "HEAD")) } returns
            makeRevisionResult()
        command.readIn(path = WORKTREE_PATH, args = makeRevParseArgs())
    }

    shouldReturnTest(expected = listOf("a.txt", "b.txt")) {
        every { shell.run(command = listOf("git", "ls-files")) } returns
            ShellResult(code = 0, out = "a.txt\n\nb.txt\n", err = "")
        command.readLines(args = makeListFilesArgs())
    }

    shouldReturnTest(expected = listOf(element = LISTED_FILE)) {
        every { shell.run(command = listOf("git", "-C", COPY_PATH, "ls-files")) } returns
            ShellResult(code = 0, out = "local.properties\n", err = "")
        command.readLinesIn(path = COPY_PATH, args = makeListFilesArgs())
    }

    shouldReturnTest(expected = makeFailedMergeResult()) {
        every { shell.run(command = listOf("git", "merge", DEV_BRANCH)) } returns makeFailedMergeResult()
        command.execute(args = listOf("merge", DEV_BRANCH))
    }

    withGivens(
        nameFn = { given -> "ссылка ${given.arg1}" },
        case(arg1 = "refs/heads/dev", arg2 = 0, arg3 = true),
        case(arg1 = "refs/heads/gone", arg2 = 1, arg3 = false),
    ) { ref, code, expected ->
        shouldReturnTest(expected) {
            every { shell.run(command = listOf("git", "rev-parse", "--verify", "--quiet", ref)) } returns
                ShellResult(code = code, out = "", err = "")
            command.hasRef(ref)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = INVALID_REFERENCE_MESSAGE) {
        every { shell.run(command = listOf("git", "switch", DEV_BRANCH)) } returns
            ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\nhint: …\n")
        command.read(args = listOf("switch", DEV_BRANCH))
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = INVALID_REFERENCE_MESSAGE) {
        every { shell.run(command = listOf("git", "-C", COPY_PATH, "switch", DEV_BRANCH)) } returns
            ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\n")
        command.readIn(path = COPY_PATH, args = listOf("switch", DEV_BRANCH))
    }
})
