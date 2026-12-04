package io.github.nakulov.standards.task.shell

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class ProcessShellSpec : BehaviorSpec({
    val shell = ProcessShell(directory = makeWorkDirectory())

    withGivens(
        nameFn = { given -> "команда ${given.arg1}" },
        case(arg1 = makeEchoCommand(), arg2 = makeEchoResult()),
        case(arg1 = makeErrorCommand(), arg2 = makeErrorResult()),
        case(arg1 = makeDirectoryNameCommand(), arg2 = makeDirectoryNameResult()),
    ) { command, expected ->
        shouldReturnTest(expected) {
            shell.run(command)
        }
    }

    withGivens(
        nameFn = { given -> "команда ${given.arg1} с вводом" },
        case(arg1 = makeCatCommand(), arg2 = STDIN_TEXT, arg3 = makeCatResult()),
        case(arg1 = makeEarlyExitCommand(), arg2 = STDIN_TEXT, arg3 = makeEarlyExitResult()),
    ) { command, input, expected ->
        shouldReturnTest(expected) {
            shell.run(command, input)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = MISSING_TOOL_MESSAGE) {
        shell.run(makeMissingToolCommand())
    }
})
