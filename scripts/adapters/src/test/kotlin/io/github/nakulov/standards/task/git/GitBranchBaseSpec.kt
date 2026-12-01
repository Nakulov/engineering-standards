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

class GitBranchBaseSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val base = GitBranchBase(command)

    given(name = "база ветки") {
        every { command.read(args = listOf("config", "branch.task/5-v.task-base", "long/5-v")) } returns ""
        `when` {
            base.setBase(branch = "task/5-v", base = "long/5-v")
            then {
                verifySequence { command.read(args = listOf("config", "branch.task/5-v.task-base", "long/5-v")) }
            }
        }
    }

    withGivens(
        nameFn = { given -> "config с кодом ${given.arg1}" },
        case(arg1 = 0, arg2 = "long/5-v\n", arg3 = "long/5-v"),
        case(arg1 = 1, arg2 = "", arg3 = null),
    ) { code, out, expected ->
        shouldReturnTest(expected) {
            every { command.execute(args = listOf("config", "--get", "branch.task/5-v.task-base")) } returns
                ShellResult(code = code, out = out, err = "")
            base.base(branch = "task/5-v")
        }
    }

    withGivens(
        nameFn = { given -> "merge-base с кодом ${given.arg1}" },
        case(arg1 = 0, arg2 = true),
        case(arg1 = 1, arg2 = false),
    ) { code, expected ->
        shouldReturnTest(expected) {
            every { command.execute(args = listOf("merge-base", "--is-ancestor", "task/1-x", "origin/dev")) } returns
                ShellResult(code = code, out = "", err = "")
            base.isAncestor(ancestor = "task/1-x", descendant = "origin/dev")
        }
    }
})
