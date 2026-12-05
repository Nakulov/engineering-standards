package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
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

    // Хвост — последняя непустая строка out + err: пустые и пробельные строки в конце пропускаются.
    withGivens(
        nameFn = { case -> "проверка не прошла: ${case.arg1}" },
        case(
            arg1 = "хвост в err после пустой строки",
            arg2 = makeFailedCheckResult(),
            arg3 = CHECK_HANDLER_FAILED_MESSAGE,
        ),
        case(
            arg1 = "вывод только в err",
            arg2 = makeErrOnlyCheckResult(),
            arg3 = CHECK_HANDLER_FAILED_MESSAGE,
        ),
        case(
            arg1 = "пробельные строки в конце",
            arg2 = makeBlankTailCheckResult(),
            arg3 = CHECK_HANDLER_FAILED_MESSAGE,
        ),
        case(
            arg1 = "вывода нет",
            arg2 = makeSilentCheckResult(),
            arg3 = CHECK_HANDLER_SILENT_MESSAGE,
        ),
    ) { name, result, message ->
        shouldThrowWithMessageTest<TaskError.Refusal>(message, options = TestOptions(name)) {
            every { shell.run(makeCheckShellCommand()) } returns result
            handler.perform(makeHandlerCheck())
        }
    }
})
