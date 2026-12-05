package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.GitAction

const val ARCHIVE_HANDLER_PLAN = "plans/pr-core.md"
const val ARCHIVE_HANDLER_SOURCE = "/repo/plans/pr-core.md"
const val ARCHIVE_HANDLER_DONE = "/main/plans/done"
const val ARCHIVE_HANDLER_COPY = "/main/plans/done/pr-core.md"
const val ARCHIVE_HANDLER_TEXT = "# task pr работает по схеме ядра\n"
const val ARCHIVE_HANDLER_MESSAGE = "Убрать план: task pr работает по схеме ядра"
const val ARCHIVE_NOT_COPIED_MESSAGE = "/repo/plans/pr-core.md: не скопирован в /main/plans/done"
const val ARCHIVE_OLD_COPY_TEXT = "# прежняя копия плана\n"
const val ARCHIVE_NOTES_PLAN = "plans/notes.md"
const val ARCHIVE_NOTES_SOURCE = "/repo/plans/notes.md"
const val ARCHIVE_NOTES_COPY = "/main/plans/done/notes.md"
const val ARCHIVE_NOTES_TEXT = "Заметки без заголовка\n"
const val ARCHIVE_TWO_PLANS_MESSAGE = "Убрать план: task pr работает по схеме ядра; notes"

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

fun makeTwoArchiveHandlerPaths(): List<String> {
    return listOf(ARCHIVE_HANDLER_PLAN, ARCHIVE_NOTES_PLAN)
}

fun makeTwoPlansHandlerArchive(): GitAction.ArchivePlans {
    return GitAction.ArchivePlans(
        paths = makeTwoArchiveHandlerPaths(),
        doneFolder = ARCHIVE_HANDLER_DONE,
        message = ARCHIVE_TWO_PLANS_MESSAGE,
    )
}
