package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class CheckActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val shell = mockk<Shell>()
    val handler = CheckActionHandler(shell)

    given(name = "проверка прошла") {
        every { shell.run(makeCheckShellCommand()) } returns makePassedCheckResult()
        `when` {
            handler.perform(makeHandlerCheck())
            then {
                verifySequence { shell.run(makeCheckShellCommand()) }
            }
        }
    }

    given(name = "проверка не прошла: отказ с последней непустой строкой вывода") {
        every { shell.run(makeCheckShellCommand()) } returns makeFailedCheckResult()
        shouldThrowWithMessageTest<TaskError.Refusal>(message = CHECK_HANDLER_FAILED_MESSAGE) {
            handler.perform(makeHandlerCheck())
        }
    }
})
