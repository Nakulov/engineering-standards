package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.LinkState
import io.github.nakulov.standards.setup.TaskLinkFacts
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import java.io.IOException
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readSymbolicLink
import kotlin.io.path.readText

private const val LINK = ".local/bin/task"
private const val BIN = ".local/bin"
private const val OLD_WRAPPER_MARKER = "# engineering-standards task-wrapper"
private const val PATH_SEPARATOR = ':'
private const val FOLDER_END = '/'

/**
 * Факты ссылки `~/.local/bin/task`: что на её месте и видит ли её терминал. Отдельно от [FileFacts]: ссылка — в
 * домашней папке, а не в репозитории.
 */
class LinkFacts
@Inject constructor(
    private val launch: Launch,
    @TaskProgram
    private val program: Path,
) {

    fun getTaskLink(): TaskLinkFacts {
        val link = launch.home
            .resolve(LINK)
        return TaskLinkFacts(
            linkPath = link.toString(),
            program = program.toString(),
            link = findLinkState(link),
            isInstalled = program.isRegularFile(),
            isBinInPath = hasBinInPath(),
        )
    }

    private fun findLinkState(link: Path): LinkState {
        return when {
            !link.exists(LinkOption.NOFOLLOW_LINKS) -> LinkState.MISSING
            link.isSymbolicLink() && link.readSymbolicLink() == program -> LinkState.TO_PROGRAM
            isOldWrapper(link) -> LinkState.OLD_WRAPPER
            else -> LinkState.FOREIGN
        }
    }

    // Обёртка bash прошлых версий — обычный файл с меткой; чужой task (например go-task) метки не несёт.
    private fun isOldWrapper(link: Path): Boolean {
        if (link.isSymbolicLink() || !link.isRegularFile()) return false
        return OLD_WRAPPER_MARKER in readLink(link)
    }

    // Файл есть, но не читается — сбой, как в FileFacts: IOException мимо TaskLauncher дала бы стектрейс. Jimfs права
    // не проверяет — случай без теста.
    private fun readLink(link: Path): String {
        return try {
            link.readText()
        } catch (error: IOException) {
            throw TaskError.Failure(message = "$link: не прочитан — проверьте права", cause = error)
        }
    }

    private fun hasBinInPath(): Boolean {
        val bin = launch.home
            .resolve(BIN)
            .toString()
        return launch.path
            .split(PATH_SEPARATOR)
            .any { entry -> entry.trimEnd(FOLDER_END) == bin }
    }
}
