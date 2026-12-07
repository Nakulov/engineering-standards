package io.github.nakulov.standards.task.install

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import kotlin.io.path.exists
import kotlin.io.path.getPosixFilePermissions
import kotlin.io.path.readText

class TaskInstallationSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeInstallFileSystem()
    val directory = fileSystem.getPath(INSTALL_DIRECTORY)
    val installation = TaskInstallation(makeInstallLaunch(fileSystem))

    shouldReturnTest(expected = null, options = TestOptions(name = "версия: task не установлен")) {
        installation.readVersion()
    }

    shouldReturnTest(OLD_VERSION, options = TestOptions(name = "версия: установлена прошлая")) {
        makeOldInstallation(fileSystem)
        installation.readVersion()
    }

    shouldReturnTest(ARCHIVE_VERSION, options = TestOptions(name = "установка: версия из архива")) {
        installation.install(makeArchive())
        installation.readVersion()
    }

    shouldReturnTest(expected = "lib\n", options = TestOptions(name = "установка: файлы без папки task-1.0.2/")) {
        installation.install(makeArchive())
        directory.resolve(LIBRARY_FILE)
            .readText()
    }

    shouldReturnTest(makeProgramPermissions(), options = TestOptions(name = "установка: bin/task запускается")) {
        installation.install(makeArchive())
        directory.resolve(PROGRAM)
            .getPosixFilePermissions()
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "установка поверх прошлой: её файлов нет")) {
        makeOldInstallation(fileSystem)
        installation.install(makeArchive())
        directory.resolve(OLD_FILE)
            .exists()
    }

    withGivens(
        nameFn = { case -> "архив: ${case.arg1} — сбой" },
        case(arg1 = "пустой", arg2 = makeEmptyArchive()),
        case(arg1 = "оборван", arg2 = makeBrokenArchive()),
    ) { name, archive ->
        shouldThrowWithMessageTest<TaskError.Failure>(BROKEN_ARCHIVE_MESSAGE, options = TestOptions(name)) {
            installation.install(archive)
        }
    }

    withGivens(
        nameFn = { case -> "архив: ${case.arg1} — прежняя установка на месте" },
        case(arg1 = "пустой", arg2 = makeEmptyArchive()),
        case(arg1 = "оборван", arg2 = makeBrokenArchive()),
    ) { name, archive ->
        shouldReturnTest(OLD_VERSION, options = TestOptions(name)) {
            makeOldInstallation(fileSystem)
            runCatching { installation.install(archive) }
            installation.readVersion()
        }
    }
})
