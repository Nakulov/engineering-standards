package io.github.nakulov.standards.task.install

import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val PACKAGES_URL = "https://maven.pkg.github.com/Nakulov/engineering-standards/io/github/nakulov/standards/task"
const val METADATA_URL = "$PACKAGES_URL/maven-metadata.xml"
const val ARCHIVE_URL = "$PACKAGES_URL/1.0.2/task-1.0.2.zip"
const val EARLIER_VERSION = "1.0.9"
const val LATER_ARCHIVE_URL = "$PACKAGES_URL/1.0.10/task-1.0.10.zip"
const val NO_RELEASES_MESSAGE = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
const val UNKNOWN_ARGUMENT = "--force"

fun makeMetadata(): ByteArray {
    return UpdateCommand::class.java
        .getResource(/* name = */ "/update/maven-metadata.xml")
        .readBytes()
}

// Номера 1.0.9, 1.0.10, 1.0.2: строкой больше 1.0.9, первая — 1.0.9, последняя — 1.0.2, номером больше — 1.0.10.
fun makeLaterMetadata(): ByteArray {
    return UpdateCommand::class.java
        .getResource(/* name = */ "/update/maven-metadata-later.xml")
        .readBytes()
}

fun makeUpdateLaunch(home: Path): Launch {
    return Launch(
        directory = home,
        debug = false,
        home = home,
        path = "",
        tempDirectory = home,
        pluginRoot = home,
    )
}

fun makeEarlierInstallation(fileSystem: FileSystem): Path {
    val directory = fileSystem.getPath(INSTALL_DIRECTORY)
    directory.createDirectories()
    directory.resolve(/* other = */ "VERSION")
        .writeText(text = "$EARLIER_VERSION\n")
    return directory
}

// Содержимое скачанного файла, которое не разбирается как метаданные: «sample» и перевод строки.
fun makeSampleBytes(): ByteArray {
    return "sample\n".toByteArray()
}
