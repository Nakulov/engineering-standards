package io.github.nakulov.standards.task.install

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class UpdateCommandSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeInstallFileSystem()
    val home = makeHomeWithGradleKey(fileSystem)
    val installation = TaskInstallation(home.resolve(TaskInstallation.DIRECTORY))
    val download = mockk<Download> {
        every { read(METADATA_URL, GRADLE_TOKEN) } returns makeMetadata()
        every { read(ARCHIVE_URL, GRADLE_TOKEN) } returns makeArchive()
    }
    // Токен — из gradle.properties домашней папки: gh не вызывается, у мока нет заглушек.
    val command = UpdateCommand(
        installation = installation,
        token = GitHubToken(makeUpdateLaunch(home), mockk<Shell>()),
        download = download,
    )
    val console = mockk<Console>(relaxUnitFun = true)

    given(name = "task не установлен") {
        `when` {
            command.run(emptyList(), console)
            then {
                verifySequence { console.line(text = "task обновлён: не установлен → 1.0.2") }
            }
        }
    }

    given(name = "установлена прошлая версия") {
        makeOldInstallation(fileSystem)
        `when` {
            command.run(emptyList(), console)
            then {
                verifySequence { console.line(text = "task обновлён: 1.0.1 → 1.0.2") }
            }
        }
    }

    given(name = "установлена последняя версия") {
        makeCurrentInstallation(fileSystem)
        `when` {
            command.run(emptyList(), console)
            then {
                verifySequence {
                    download.read(METADATA_URL, GRADLE_TOKEN)
                    console.line(text = "task 1.0.2 — последняя версия")
                }
            }
        }
    }

    given(name = "номера 1.0.9, 1.0.10 и 1.0.2, установлена 1.0.9") {
        every { download.read(METADATA_URL, GRADLE_TOKEN) } returns makeLaterMetadata()
        every { download.read(LATER_ARCHIVE_URL, GRADLE_TOKEN) } returns makeArchive()
        makeEarlierInstallation(fileSystem)
        `when` {
            command.run(emptyList(), console)
            then {
                verifySequence {
                    download.read(METADATA_URL, GRADLE_TOKEN)
                    download.read(LATER_ARCHIVE_URL, GRADLE_TOKEN)
                    console.line(text = "task обновлён: 1.0.9 → 1.0.10")
                }
            }
        }
    }

    shouldReturnTest(ARCHIVE_VERSION, options = TestOptions(name = "после обновления установлена 1.0.2")) {
        command.run(emptyList(), console)
        installation.readVersion()
    }

    withGivens(
        nameFn = { case -> "нет версий: ${case.arg1}" },
        case(arg1 = "метаданных нет", arg2 = null),
        case(arg1 = "в метаданных нет <version>", arg2 = makeSampleBytes()),
    ) { name, metadata ->
        shouldThrowWithMessageTest<TaskError.Failure>(NO_RELEASES_MESSAGE, options = TestOptions(name)) {
            every { download.read(METADATA_URL, GRADLE_TOKEN) } returns metadata
            command.run(emptyList(), console)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = "нет архива task 1.0.2 в GitHub Packages") {
        every { download.read(ARCHIVE_URL, GRADLE_TOKEN) } returns null
        command.run(emptyList(), console)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = "task update — без аргументов") {
        command.run(args = listOf(UNKNOWN_ARGUMENT), console = console)
    }
})
