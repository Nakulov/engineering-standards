package io.github.nakulov.standards.plugin

import java.io.File
import java.nio.file.Files

// Временная копия: makeTempDir перенесена в :repo-checks, а Python-спеки :scripts живут здесь до PR 6; удалить при их переносе.
fun makeTempDir(prefix: String): File {
    val base = File(System.getProperty(/* key = */ "task.cache"), /* child = */ "plugin")
    base.mkdirs()
    return Files.createTempDirectory(/* dir = */ base.toPath(), /* prefix = */ prefix)
        .toFile()
}
