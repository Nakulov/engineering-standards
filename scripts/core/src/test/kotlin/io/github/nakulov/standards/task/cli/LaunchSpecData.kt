package io.github.nakulov.standards.task.cli

import java.nio.file.FileSystem
import java.nio.file.Path

fun makeLaunch(fileSystem: FileSystem): Launch {
    return Launch(
        directory = fileSystem.getPath(/* first = */ "/work"),
        debug = false,
        home = fileSystem.getPath(/* first = */ "/home/user"),
        path = "/usr/bin:/bin",
        tempDirectory = fileSystem.getPath(/* first = */ "/tmp"),
        pluginRoot = fileSystem.getPath(/* first = */ "/home/user/.local/share/engineering-standards/task"),
    )
}

fun makeScratchDirectory(fileSystem: FileSystem): Path {
    return fileSystem.getPath(/* first = */ "/tmp/engineering-standards")
}
