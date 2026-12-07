package io.github.nakulov.standards.task.install

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.FileSystem
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val INSTALL_DIRECTORY = "$HOME/.local/share/engineering-standards/task"
const val ARCHIVE_VERSION = "1.0.2"
const val OLD_VERSION = "1.0.1"
const val PROGRAM = "bin/task"
const val OLD_FILE = "lib/old.txt"
const val LIBRARY_FILE = "lib/task.txt"
const val BROKEN_ARCHIVE_MESSAGE = "архив task повреждён — повторите task update"

// Права на запуск bin/task — атрибут posix: в Configuration.unix() Jimfs его нет, вид добавлен явно.
fun makeInstallFileSystem(): FileSystem {
    val configuration = Configuration.unix()
        .toBuilder()
        .setAttributeViews(/* first = */ "basic", "posix")
        .build()
    return Jimfs.newFileSystem(configuration)
}

fun makeInstallLaunch(fileSystem: FileSystem): Launch {
    val home = fileSystem.getPath(HOME)
    return makeTokenLaunch(home)
}

// Установка прошлой версии с файлом, которого нет в новом архиве.
fun makeOldInstallation(fileSystem: FileSystem): Path {
    val directory = fileSystem.getPath(INSTALL_DIRECTORY)
    directory.resolve(OLD_FILE)
        .parent
        .createDirectories()
    directory.resolve(OLD_FILE)
        .writeText(text = "old\n")
    directory.resolve(/* other = */ "VERSION")
        .writeText(text = "$OLD_VERSION\n")
    return directory
}

// Установка той же версии, что в архиве.
fun makeCurrentInstallation(fileSystem: FileSystem): Path {
    val directory = fileSystem.getPath(INSTALL_DIRECTORY)
    directory.createDirectories()
    directory.resolve(/* other = */ "VERSION")
        .writeText(text = "$ARCHIVE_VERSION\n")
    return directory
}

// Образец — ресурс тестов, собранный jar из папки task-1.0.2/: так раскладывает архив distZip.
fun makeArchive(): ByteArray {
    return TaskInstallation::class.java
        .getResource(/* name = */ "/install/task-1.0.2.zip")
        .readBytes()
}

// Ответ без архива: ни одной записи.
fun makeEmptyArchive(): ByteArray {
    return byteArrayOf()
}

// Первые 150 байт образца: архив оборван посреди записей — распаковка падает IOException.
fun makeBrokenArchive(): ByteArray {
    return TaskInstallation::class.java
        .getResource(/* name = */ "/install/task-broken.zip")
        .readBytes()
}

fun makeProgramPermissions(): Set<PosixFilePermission> {
    return PosixFilePermissions.fromString(/* perms = */ "rwxr-xr-x")
}
