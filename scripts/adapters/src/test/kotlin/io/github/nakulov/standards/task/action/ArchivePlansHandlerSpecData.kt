package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction

const val ARCHIVE_HANDLER_PLAN = "plans/pr-core.md"
const val ARCHIVE_HANDLER_SOURCE = "/repo/plans/pr-core.md"
const val ARCHIVE_HANDLER_DONE = "/main/plans/done"
const val ARCHIVE_HANDLER_COPY = "/main/plans/done/pr-core.md"
const val ARCHIVE_HANDLER_TEXT = "# task pr работает по схеме ядра\n"
const val ARCHIVE_HANDLER_MESSAGE = "Убрать план: task pr работает по схеме ядра"
const val ARCHIVE_NOT_COPIED_MESSAGE = "/repo/plans/pr-core.md: не скопирован в /main/plans/done"

fun makeArchiveHandlerPaths(): List<String> {
    return listOf(element = ARCHIVE_HANDLER_PLAN)
}

fun makeHandlerArchive(): GitAction.ArchivePlans {
    return GitAction.ArchivePlans(
        paths = makeArchiveHandlerPaths(),
        doneFolder = ARCHIVE_HANDLER_DONE,
        message = ARCHIVE_HANDLER_MESSAGE,
    )
}
