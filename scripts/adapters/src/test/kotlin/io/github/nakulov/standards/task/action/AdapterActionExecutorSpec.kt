package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class AdapterActionExecutorSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHubActionHandler>()
    val git = mockk<GitActionHandler>()
    val branch = mockk<BranchActionHandler>()
    val file = mockk<FileActionHandler>()
    val check = mockk<CheckActionHandler>()
    val release = mockk<ReleaseActionHandler>()
    val executor = AdapterActionExecutor(
        gitHub = gitHub,
        git = git,
        branch = branch,
        file = file,
        check = check,
        release = release,
    )

    given(name = "действие области GitHub") {
        every { gitHub.perform(makeMove()) } returns null
        `when` {
            executor.perform(makeMove())
            then {
                verifySequence { gitHub.perform(makeMove()) }
            }
        }
    }

    given(name = "итог обработчика GitHub — итог исполнителя") {
        every { gitHub.perform(makeMove()) } returns PR_HANDLER_URL
        `when` {
            val result = executor.perform(makeMove())
            then {
                result shouldBe PR_HANDLER_URL
                verifySequence { gitHub.perform(makeMove()) }
            }
        }
    }

    given(name = "действие области git") {
        justRun { git.perform(makeExecutorPush()) }
        `when` {
            executor.perform(makeExecutorPush())
            then {
                verifySequence { git.perform(makeExecutorPush()) }
            }
        }
    }

    given(name = "действие области ветки задачи") {
        justRun { branch.perform(makeExecutorSwitch()) }
        `when` {
            executor.perform(makeExecutorSwitch())
            then {
                verifySequence { branch.perform(makeExecutorSwitch()) }
            }
        }
    }

    given(name = "действие области файлов") {
        justRun { file.perform(makeExecutorWrite()) }
        `when` {
            executor.perform(makeExecutorWrite())
            then {
                verifySequence { file.perform(makeExecutorWrite()) }
            }
        }
    }

    given(name = "действие области проверок") {
        justRun { check.perform(makeExecutorCheck()) }
        `when` {
            executor.perform(makeExecutorCheck())
            then {
                verifySequence { check.perform(makeExecutorCheck()) }
            }
        }
    }

    given(name = "действие области релизов") {
        justRun { release.perform(makeExecutorRelease()) }
        `when` {
            executor.perform(makeExecutorRelease())
            then {
                verifySequence { release.perform(makeExecutorRelease()) }
            }
        }
    }

    given(name = "обработчик упал") {
        val failure = makeMoveFailure()
        every { gitHub.perform(makeMove()) } throws failure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                executor.perform(makeMove())
            }
            then {
                error shouldBeSameInstanceAs failure
            }
        }
    }

    given(name = "действие области без обработчика") {
        val action = mockk<Action> {
            every { describe() } returns UNKNOWN_DESCRIPTION
        }
        shouldThrowWithMessageTest<TaskError.Failure>(message = UNKNOWN_AREA_MESSAGE) {
            executor.perform(action)
        }
    }
})
