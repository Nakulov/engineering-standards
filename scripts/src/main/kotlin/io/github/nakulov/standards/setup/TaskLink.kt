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
        return listOfNotNull(makeLinkFinding(mode), findPathNote())
    }

    private fun makeLinkFinding(mode: Setup.Mode): Finding {
        val link = home.resolve(LINK)
        val program = home.resolve(TaskInstallation.DIRECTORY)
            .resolve(PROGRAM)
        val hasLink = link.exists(LinkOption.NOFOLLOW_LINKS)
        return when {
            !program.isRegularFile() -> makeFinding(Finding.Status.NOTE, NOT_INSTALLED)

            link.isSymbolicLink() && link.readSymbolicLink() == program ->
                makeFinding(Finding.Status.OK, text = "ссылка на установленный task")

            hasLink && !isOldWrapper(link) ->
                makeFinding(Finding.Status.NOTE, text = "чужая программа, не трогаю — task из терминала: $program")

            !mode.apply && !hasLink ->
                makeFinding(Finding.Status.NOTE, text = "ссылки нет — task из терминала не найдётся, поставит setup")

            !mode.apply ->
                makeFinding(Finding.Status.DEVIATION, text = "обёртка прошлой версии — setup заменит её ссылкой")

            else -> installLink(
                link = link,
                program = program,
                wasWrapper = hasLink,
            )
        }
    }

    // Заметка, когда ~/.local/bin нет в PATH: ссылка стоит, а task из терминала не находится.
    private fun findPathNote(): Finding? {
        val bin = home.resolve(BIN)
            .toString()
        val hasBin = path.split(':')
            .any { entry -> entry.trimEnd('/') == bin }
        if (hasBin) {
            return null
        }
        val note = "~/$BIN нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/$BIN:\$PATH\""
        return Finding(
            status = Finding.Status.NOTE,
            area = AREA,
            text = note,
        )
    }

    private fun isOldWrapper(link: Path): Boolean {
        return !link.isSymbolicLink() && link.isRegularFile() && OLD_WRAPPER_MARKER in link.readText()
    }

    private fun installLink(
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
        return makeFinding(Finding.Status.FIXED, text = "$action — $MACHINE_RECORD")
    }

    private fun makeFinding(status: Finding.Status, text: String): Finding {
        return Finding(
            status = status,
            area = AREA,
            text = "~/$LINK: $text",
        )
    }
}
