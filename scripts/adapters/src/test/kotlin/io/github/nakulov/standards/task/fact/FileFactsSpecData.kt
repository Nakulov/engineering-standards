package io.github.nakulov.standards.task.fact

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.setup.GitignoreFacts
import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val FACTS_PLUGIN_ROOT = "/install"
const val FACTS_HOME = "/home/u"
const val FACTS_TEMP = "/tmp"
const val FACTS_PATH = "/home/u/.local/bin:/usr/bin"
const val FACTS_GITIGNORE_TEMPLATE = "/install/templates/project/gitignore"
const val FACTS_PROJECT_GITIGNORE = "/repo/.gitignore"
const val FACTS_BLOCK = "build/\n"
const val FACTS_GITIGNORE = "*.log\n"
const val NO_GITIGNORE_TEMPLATE_MESSAGE = "templates/project/gitignore: нет в установке task — переустановите"
const val UNREADABLE_GITIGNORE_MESSAGE = "/repo/.gitignore: не прочитан — проверьте права"

fun makeFactsFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

fun makeFactsLaunch(fileSystem: FileSystem): Launch {
    return Launch(
        directory = fileSystem.getPath(ROOT),
        debug = false,
        home = fileSystem.getPath(FACTS_HOME),
        path = FACTS_PATH,
        tempDirectory = fileSystem.getPath(FACTS_TEMP),
        pluginRoot = fileSystem.getPath(FACTS_PLUGIN_ROOT),
    )
}

// Файл с текстом и папками над ним — в установке или в проекте.
fun makeFactsFile(
    fileSystem: FileSystem,
    path: String,
    text: String,
): Path {
    val file = fileSystem.getPath(path)
    file.parent
        .createDirectories()
    file.writeText(text)
    return file
}

// Папка на месте файла: файл есть, но не читается.
fun makeFactsFolder(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
        .createDirectories()
}

fun makeMissingGitignoreFacts(): GitignoreFacts {
    return GitignoreFacts(block = FACTS_BLOCK)
}

fun makeProjectGitignoreFacts(): GitignoreFacts {
    return GitignoreFacts(block = FACTS_BLOCK, current = FACTS_GITIGNORE)
}
