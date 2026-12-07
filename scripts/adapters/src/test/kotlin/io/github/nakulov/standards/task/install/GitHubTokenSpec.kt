package io.github.nakulov.standards.task.install

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class GitHubTokenSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeTokenFileSystem()
    val shell = mockk<Shell> {
        every { run(makeGhTokenCommand()) } returns makeGhTokenResult()
    }

    withGivens(
        nameFn = { case -> "токен: ${case.arg1}" },
        case(
            arg1 = "gpr.key в gradle.properties",
            arg2 = GRADLE_TOKEN,
            arg3 = { makeHomeWithGradleKey(fileSystem) },
        ),
        case(
            arg1 = "нет gradle.properties — gh",
            arg2 = GH_TOKEN,
            arg3 = { makeHome(fileSystem) },
        ),
        case(
            arg1 = "нет gpr.key — gh",
            arg2 = GH_TOKEN,
            arg3 = { makeHomeWithoutGradleKey(fileSystem) },
        ),
        case(
            arg1 = "gpr.key с пробелами вокруг =",
            arg2 = GRADLE_TOKEN,
            arg3 = { makeHomeWithSpacedGradleKey(fileSystem) },
        ),
        case(
            arg1 = "пустой gpr.key — gh",
            arg2 = GH_TOKEN,
            arg3 = { makeHomeWithEmptyGradleKey(fileSystem) },
        ),
    ) { name, expected, homeSupplier ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            GitHubToken(makeTokenLaunch(homeSupplier()), shell).find()
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(NO_TOKEN_MESSAGE) {
        every { shell.run(makeGhTokenCommand()) } returns makeGhFailedResult()
        GitHubToken(makeTokenLaunch(makeHome(fileSystem)), shell).find()
    }
})
