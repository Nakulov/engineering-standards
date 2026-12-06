package io.github.nakulov.standards.task.fact

import java.nio.file.Path
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/** Имена файлов папки [folder] по алфавиту; папки нет — пусто. */
internal fun listFileNames(folder: Path): List<String> {
    if (!folder.isDirectory()) return emptyList()
    return folder.listDirectoryEntries()
        .filter { file -> file.isRegularFile() }
        .map { file -> file.name }
        .sorted()
}
