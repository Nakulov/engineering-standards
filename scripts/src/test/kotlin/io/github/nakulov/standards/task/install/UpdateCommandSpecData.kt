package io.github.nakulov.standards.task.install

import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val PACKAGES_URL = "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task"
const val METADATA_URL = "$PACKAGES_URL/maven-metadata.xml"
const val ARCHIVE_URL = "$PACKAGES_URL/1.0.2/task-1.0.2.zip"
const val LATER_VERSION = "1.0.10"
const val NO_RELEASES_MESSAGE = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
const val UNKNOWN_ARGUMENT = "--force"

fun makeMetadata(): ByteArray {
    return UpdateCommand::class.java
        .getResource(/* name = */ "/update/maven-metadata.xml")
        .readBytes()
}

// Номера 1.0.9 и 1.0.10: строкой «1.0.9» больше, номером — меньше.
fun makeLaterMetadata(): ByteArray {
    return UpdateCommand::class.java
        .getResource(/* name = */ "/update/maven-metadata-later.xml")
        .readBytes()
}

fun makeLaterInstallation(fileSystem: FileSystem): Path {
    val directory = fileSystem.getPath(INSTALL_DIRECTORY)
    directory.createDirectories()
    directory.resolve(/* other = */ "VERSION")
        .writeText(text = "$LATER_VERSION\n")
    return directory
}
