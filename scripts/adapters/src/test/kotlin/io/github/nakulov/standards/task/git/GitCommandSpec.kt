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

    shouldReturnTest(expected = "abc123") {
        every { shell.run(command = listOf("git", "rev-parse", "HEAD")) } returns
            ShellResult(code = 0, out = "abc123\n", err = "")
        command.read(args = listOf("rev-parse", "HEAD"))
    }

    shouldReturnTest(expected = "abc123") {
        every { shell.run(command = listOf("git", "-C", "/repo/.worktrees/x", "rev-parse", "HEAD")) } returns
            ShellResult(code = 0, out = "abc123\n", err = "")
        command.readIn(path = "/repo/.worktrees/x", args = listOf("rev-parse", "HEAD"))
    }

    shouldReturnTest(expected = listOf("a.txt", "b.txt")) {
        every { shell.run(command = listOf("git", "ls-files")) } returns
            ShellResult(code = 0, out = "a.txt\n\nb.txt\n", err = "")
        command.readLines(args = listOf(element = "ls-files"))
    }

    shouldReturnTest(expected = listOf(element = "local.properties")) {
        every { shell.run(command = listOf("git", "-C", "/copy", "ls-files")) } returns
            ShellResult(code = 0, out = "local.properties\n", err = "")
        command.readLinesIn(path = "/copy", args = listOf(element = "ls-files"))
    }

    shouldReturnTest(expected = ShellResult(code = 1, out = "", err = "")) {
        every { shell.run(command = listOf("git", "merge", "dev")) } returns ShellResult(code = 1, out = "", err = "")
        command.execute(args = listOf("merge", "dev"))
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

    shouldThrowWithMessageTest<TaskError.Failure>(message = "git switch: fatal: invalid reference: dev") {
        every { shell.run(command = listOf("git", "switch", "dev")) } returns
            ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\nhint: …\n")
        command.read(args = listOf("switch", "dev"))
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = "git switch: fatal: invalid reference: dev") {
        every { shell.run(command = listOf("git", "-C", "/copy", "switch", "dev")) } returns
            ShellResult(code = 128, out = "", err = "fatal: invalid reference: dev\n")
        command.readIn(path = "/copy", args = listOf("switch", "dev"))
    }
})
