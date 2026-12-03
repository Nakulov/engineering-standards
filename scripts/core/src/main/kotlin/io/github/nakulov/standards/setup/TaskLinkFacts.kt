package io.github.nakulov.standards.setup

import io.github.nakulov.standards.action.FileAction

private const val AREA = "машина"
private const val NOT_INSTALLED = "task не установлен — в клоне стандарта: ./gradlew :app:installDist"
private const val FOREIGN = "чужая программа, не трогаю — task из терминала:"
private const val NO_BIN_IN_PATH = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: " +
    "export PATH=\"\$HOME/.local/bin:\$PATH\""

/**
 * Факты ссылки `~/.local/bin/task` — одна на машину, единственная запись `setup` вне репозитория: [linkPath] и
 * [program] — абсолютные пути ссылки и установленного task, [link] — что на месте ссылки, [isInstalled] — task
 * установлен, [isBinInPath] — папка ссылки есть в `PATH`.
 */
data class TaskLinkFacts(
    val linkPath: String,
    val program: String,
    val link: LinkState,
    val isInstalled: Boolean,
    val isBinInPath: Boolean,
)

/**
 * Ссылка на установленный task: ссылки нет или на её месте обёртка прошлой версии — поставить ссылку; чужой `task`
 * (например go-task) не трогается. Без ссылки `task` из терминала не найдётся — в `--check` это отклонение. Папки
 * ссылки нет в `PATH` — заметка: ссылка стоит, а терминал её не видит.
 */
fun TaskLinkFacts.decideTaskLink(): StepResult {
    val pathNotes = if (isBinInPath) emptyList() else listOf(makeNote(NO_BIN_IN_PATH))
    if (!isInstalled) {
        val notInstalled = makeNote(text = "$linkPath: $NOT_INSTALLED")
        return StepResult(
            area = AREA,
            actions = emptyList(),
            messages = listOf(notInstalled) + pathNotes,
        )
    }
    return StepResult(
        area = AREA,
        actions = findLinkActions(),
        messages = findForeignNotes() + pathNotes,
    )
}

private fun TaskLinkFacts.findLinkActions(): List<FileAction.LinkFile> {
    return when (link) {
        LinkState.MISSING -> listOf(makeLink(isReplacingWrapper = false))
        LinkState.OLD_WRAPPER -> listOf(makeLink(isReplacingWrapper = true))
        LinkState.TO_PROGRAM, LinkState.FOREIGN -> emptyList()
    }
}

private fun TaskLinkFacts.makeLink(isReplacingWrapper: Boolean): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = linkPath,
        target = program,
        isReplacingWrapper = isReplacingWrapper,
    )
}

private fun TaskLinkFacts.findForeignNotes(): List<StepMessage> {
    if (link != LinkState.FOREIGN) return emptyList()
    return listOf(makeNote(text = "$linkPath: $FOREIGN $program"))
}

private fun makeNote(text: String): StepMessage {
    return StepMessage(kind = MessageKind.NOTE, text = text)
}
