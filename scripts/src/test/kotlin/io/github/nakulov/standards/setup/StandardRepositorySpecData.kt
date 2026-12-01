package io.github.nakulov.standards.setup

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val STANDARD_ROOT = "/work/engineering-standards"
const val OTHER_PLUGIN_ROOT = "/work/other-plugin"
const val PLAIN_PROJECT = "/work/project"
const val STANDARD_MANIFEST = "{\n  \"name\": \"engineering-standards\"\n}\n"
const val OTHER_MANIFEST = "{\n  \"name\": \"other-plugin\"\n}\n"

// Три репозитория в памяти: стандарт, другой плагин и проект без манифеста.
fun makeRepositoriesFileSystem(): FileSystem {
    val fileSystem = Jimfs.newFileSystem(Configuration.unix())
    makeManifest(
        fileSystem = fileSystem,
        root = STANDARD_ROOT,
        text = STANDARD_MANIFEST,
    )
    makeManifest(
        fileSystem = fileSystem,
        root = OTHER_PLUGIN_ROOT,
        text = OTHER_MANIFEST,
    )
    fileSystem.getPath(PLAIN_PROJECT)
        .createDirectories()
    return fileSystem
}

private fun makeManifest(
    fileSystem: FileSystem,
    root: String,
    text: String,
): Path {
    val manifest = fileSystem.getPath(root, /* ...more = */ ".claude-plugin/plugin.json")
    manifest.parent
        .createDirectories()
    manifest.writeText(text)
    return manifest
}
