package io.github.nakulov.standards.setup

import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.install.TaskInstallation
import java.io.IOException
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readSymbolicLink
import kotlin.io.path.readText

private const val AREA = "машина"
private const val BIN = ".local/bin"
private const val LINK = ".local/bin/task"
private const val PROGRAM = "bin/task"
private const val OLD_WRAPPER_MARKER = "# engineering-standards task-wrapper"
private const val MACHINE_RECORD = "запись вне репозитория, одна на машину"
private const val NOT_INSTALLED = "task не установлен — в клоне стандарта: ./gradlew :scripts:installDist"

/**
 * Ссылка `~/.local/bin/task` на установленный task (папка [TaskInstallation.DIRECTORY]): одна на машину, единственная
 * запись `setup` вне репозитория. Обёртку bash прошлых версий (метка [OLD_WRAPPER_MARKER]) заменяет ссылкой; чужой
 * `task` (например go-task) не трогает. `--check` без ссылки — заметка: на CI и чужих машинах её нет.
 */
class TaskLink(
    private val home: Path,
    private val path: String,
) : Setup.Step {

    override fun run(mode: Setup.Mode): List<Finding> {
        val link = home.resolve(LINK)
        val program = home.resolve(TaskInstallation.DIRECTORY)
            .resolve(PROGRAM)
        val hasLink = link.exists(LinkOption.NOFOLLOW_LINKS)
        val finding = when {
            !program.isRegularFile() -> finding(Finding.Status.NOTE, NOT_INSTALLED)

            link.isSymbolicLink() && link.readSymbolicLink() == program ->
                finding(Finding.Status.OK, text = "ссылка на установленный task")

            hasLink && !isOldWrapper(link) ->
                finding(Finding.Status.NOTE, text = "чужая программа, не трогаю — task из терминала: $program")

            !mode.apply && !hasLink ->
                finding(Finding.Status.NOTE, text = "ссылки нет — task из терминала не найдётся, поставит setup")

            !mode.apply ->
                finding(Finding.Status.DEVIATION, text = "обёртка прошлой версии — setup заменит её ссылкой")

            else -> install(link, program, wasWrapper = hasLink)
        }
        val bin = home.resolve(BIN)
            .toString()
        if (path.split(':').any { entry -> entry.trimEnd('/') == bin }) {
            return listOf(finding)
        }
        val note = "~/$BIN нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/$BIN:\$PATH\""
        return listOf(finding, Finding(status = Finding.Status.NOTE, area = AREA, text = note))
    }

    private fun isOldWrapper(link: Path): Boolean {
        return !link.isSymbolicLink() && link.isRegularFile() && OLD_WRAPPER_MARKER in link.readText()
    }

    private fun install(
        link: Path,
        program: Path,
        wasWrapper: Boolean,
    ): Finding {
        try {
            link.parent
                .createDirectories()
            link.deleteIfExists()
            link.createSymbolicLinkPointingTo(program)
        } catch (error: IOException) {
            throw TaskError.Failure(message = "~/$LINK: не записана — проверьте права на ~/$BIN", cause = error)
        }
        val action = if (wasWrapper) "обёртка заменена ссылкой" else "ссылка поставлена"
        return finding(Finding.Status.FIXED, text = "$action — $MACHINE_RECORD")
    }

    private fun finding(status: Finding.Status, text: String): Finding {
        return Finding(status = status, area = AREA, text = "~/$LINK: $text")
    }
}
