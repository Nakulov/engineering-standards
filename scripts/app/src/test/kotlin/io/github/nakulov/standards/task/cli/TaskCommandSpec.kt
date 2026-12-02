package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.PrintHelpMessage
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.obj
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import kotlin.io.path.createDirectory

class TaskCommandSpec : BehaviorSpec({
    // Корень Clikt хранит контекст разбора, а случай с -C создаёт папку: каждому случаю — свой корень и своя папка.
    isolationMode = IsolationMode.InstancePerRoot

    val directory = makeWorkDirectory()
    // update раньше start: справка ставит команды по имени, а не по порядку набора.
    val root = TaskCommand(
        launch = makeLaunch(directory),
        commands = setOf(makeUpdateCommand(), makeStartCommand()),
    )

    withGivens(
        nameFn = { case -> "аргументы корня: ${case.arg1}" },
        case(arg1 = makeNoDirectoryArgs(), arg2 = NO_DIRECTORY_HELP),
        case(arg1 = makeMissingDirectoryArgs(), arg2 = MISSING_DIRECTORY_HELP),
        case(arg1 = makeUnknownCommandArgs(), arg2 = UNKNOWN_COMMAND_HELP),
    ) { args, help ->
        `when` {
            val error = shouldThrow<UsageError> {
                root.execute(args)
            }
            then {
                root.getFormattedHelp(error) shouldBe help
            }
        }
    }

    withGivens(
        nameFn = { case -> "справка: ${case.arg1}" },
        case(arg1 = makeNoArgs(), arg2 = ROOT_HELP),
        case(arg1 = makeHelpArgs(), arg2 = ROOT_HELP),
        case(arg1 = makeStartHelpArgs(), arg2 = START_HELP),
    ) { args, help ->
        `when` {
            val error = shouldThrow<PrintHelpMessage> {
                root.execute(args)
            }
            then {
                error.statusCode shouldBe 0
                root.getFormattedHelp(error) shouldBe help
            }
        }
    }

    given(name = "-C с относительной папкой") {
        val child = directory.resolve(CHILD_DIRECTORY)
            .createDirectory()
        `when` {
            root.execute(makeChildStartArgs())
            then {
                root.currentContext.obj shouldBe child
            }
        }
    }

    given(name = "без -C") {
        `when` {
            root.execute(makeStartCommandArgs())
            then {
                root.currentContext.obj shouldBe directory
            }
        }
    }
})
