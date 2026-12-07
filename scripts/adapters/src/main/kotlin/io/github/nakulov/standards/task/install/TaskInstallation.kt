package io.github.nakulov.standards.task.install

import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import jakarta.inject.Inject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.moveTo
import kotlin.io.path.outputStream
import kotlin.io.path.readText
import kotlin.io.path.setPosixFilePermissions

private const val VERSION_FILE = "VERSION"
private const val PROGRAMS = "bin/"
private const val PROGRAM_PERMISSIONS = "rwxr-xr-x"
private const val BROKEN_ARCHIVE = "архив task повреждён — повторите task update"
private const val NOT_REPLACED = "task не заменён — повторите task update"

/**
 * Установленный task — папка из архива `distZip`: номер версии в файле `VERSION`, замена на новую версию целиком.
 * Новая версия распаковывается рядом и проверяется; прежняя уходит в сторону и удаляется, только когда новая встала
 * на место. Пустой или битый архив — [TaskError.Failure], прежняя установка не тронута.
 */
class TaskInstallation
@Inject constructor(
    launch: Launch,
) {

    companion object {

        // Папка установки от домашней папки; ссылка ~/.local/bin/task ведёт в её bin/task.
        const val DIRECTORY = ".local/share/engineering-standards/task"
    }

    private val directory: Path = launch.home.resolve(DIRECTORY)

    fun readVersion(): String? {
        val file = directory.resolve(VERSION_FILE)
        if (!file.isRegularFile()) {
            return null
        }
        return file.readText()
            .trim()
    }

    @OptIn(ExperimentalPathApi::class)
    fun install(archive: ByteArray) {
        val name = directory.fileName
            .toString()
        // Свой суффикс на запуск: две сессии, стартовавшие разом, не распаковывают в одну папку.
        val run = UUID.randomUUID()
        val unpacked = directory.resolveSibling(/* other = */ "$name.new-$run")
        try {
            unpack(archive, unpacked)
        } catch (error: IOException) {
            unpacked.deleteRecursively()
            throw TaskError.Failure(message = BROKEN_ARCHIVE, cause = error)
        }
        // Не zip или пустой — ZipInputStream не падает, а не отдаёт записей: признак целого архива — VERSION.
        if (!unpacked.resolve(VERSION_FILE).isRegularFile()) {
            unpacked.deleteRecursively()
            throw TaskError.Failure(message = BROKEN_ARCHIVE)
        }
        replace(unpacked, previous = directory.resolveSibling(/* other = */ "$name.old-$run"))
    }

    @OptIn(ExperimentalPathApi::class)
    private fun replace(unpacked: Path, previous: Path) {
        if (directory.exists()) {
            directory.moveTo(previous)
        }
        try {
            unpacked.moveTo(directory)
        } catch (error: IOException) {
            // Ветка только кодом, без теста: перенос внутри одной папки падает, лишь если место заняли между двумя
            // переносами (вторая сессия) — в тесте это не воспроизвести. Прежняя установка возвращается на место.
            if (previous.exists() && !directory.exists()) {
                previous.moveTo(directory)
            }
            throw TaskError.Failure(message = NOT_REPLACED, cause = error)
        }
        previous.deleteRecursively()
    }

    private fun unpack(archive: ByteArray, target: Path) {
        ZipInputStream(ByteArrayInputStream(archive)).use { zip ->
            generateSequence { zip.nextEntry }
                .forEach { entry ->
                    unpackEntry(
                        zip = zip,
                        entry = entry,
                        target = target,
                    )
                }
        }
    }

    // Записи архива лежат в папке task-<версия>/: первая часть пути отбрасывается, сама папка не создаётся.
    private fun unpackEntry(
        zip: ZipInputStream,
        entry: ZipEntry,
        target: Path,
    ) {
        val name = entry.name
            .substringAfter(delimiter = '/')
        if (name.isEmpty()) return
        val file = target.resolve(name)
        if (entry.isDirectory) {
            file.createDirectories()
            return
        }
        file.parent
            .createDirectories()
        file.outputStream()
            .use { output -> zip.copyTo(output) }
        if (name.startsWith(PROGRAMS)) {
            file.setPosixFilePermissions(PosixFilePermissions.fromString(PROGRAM_PERMISSIONS))
        }
    }
}
