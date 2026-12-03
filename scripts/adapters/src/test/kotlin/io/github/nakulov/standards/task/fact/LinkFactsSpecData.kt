package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.setup.LinkState
import io.github.nakulov.standards.setup.TaskLinkFacts
import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo

const val LINK_FACTS_LINK = "/home/u/.local/bin/task"
const val LINK_FACTS_PROGRAM = "/home/u/.local/share/engineering-standards/task/bin/task"
const val LINK_FACTS_FOREIGN_PROGRAM = "/opt/homebrew/bin/task"
const val LINK_FACTS_PATH = "/home/u/.local/bin:/usr/bin"
const val LINK_FACTS_SLASH_PATH = "/usr/bin:/home/u/.local/bin/"
const val LINK_FACTS_NO_BIN_PATH = "/usr/bin"
const val LINK_FACTS_OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
const val LINK_FACTS_FOREIGN_TASK = "#!/bin/sh\necho go-task\n"

fun makeLinkLaunch(fileSystem: FileSystem, path: String): Launch {
    return Launch(
        directory = fileSystem.getPath(ROOT),
        debug = false,
        home = fileSystem.getPath(FACTS_HOME),
        path = path,
        tempDirectory = fileSystem.getPath(FACTS_TEMP),
        pluginRoot = fileSystem.getPath(FACTS_PLUGIN_ROOT),
    )
}

fun makeLinkProgramPath(fileSystem: FileSystem): Path {
    return fileSystem.getPath(LINK_FACTS_PROGRAM)
}

// Установленный task без ссылки.
fun makeInstalledProgram(fileSystem: FileSystem): Path {
    return makeFactsFile(
        fileSystem,
        path = LINK_FACTS_PROGRAM,
        text = "#!/bin/sh\n",
    )
}

fun makeProgramLink(fileSystem: FileSystem): Path {
    makeInstalledProgram(fileSystem)
    return makeLinkFolder(fileSystem)
        .createSymbolicLinkPointingTo(fileSystem.getPath(LINK_FACTS_PROGRAM))
}

// Обёртка bash прошлых версий setup — с меткой.
fun makeOldWrapper(fileSystem: FileSystem): Path {
    makeInstalledProgram(fileSystem)
    return makeFactsFile(
        fileSystem,
        path = LINK_FACTS_LINK,
        text = LINK_FACTS_OLD_WRAPPER,
    )
}

// Чужой task (например go-task) — файл без метки.
fun makeForeignTask(fileSystem: FileSystem): Path {
    makeInstalledProgram(fileSystem)
    return makeFactsFile(
        fileSystem,
        path = LINK_FACTS_LINK,
        text = LINK_FACTS_FOREIGN_TASK,
    )
}

// Чужая ссылка — на программу вне установки.
fun makeForeignLink(fileSystem: FileSystem): Path {
    makeInstalledProgram(fileSystem)
    return makeLinkFolder(fileSystem)
        .createSymbolicLinkPointingTo(fileSystem.getPath(LINK_FACTS_FOREIGN_PROGRAM))
}

fun makeNotInstalledTaskLinkFacts(): TaskLinkFacts {
    return makeAdapterLinkFacts(
        link = LinkState.MISSING,
        isInstalled = false,
        isBinInPath = true,
    )
}

fun makeInstalledTaskLinkFacts(link: LinkState): TaskLinkFacts {
    return makeAdapterLinkFacts(
        link = link,
        isInstalled = true,
        isBinInPath = true,
    )
}

fun makeNoBinTaskLinkFacts(): TaskLinkFacts {
    return makeAdapterLinkFacts(
        link = LinkState.MISSING,
        isInstalled = true,
        isBinInPath = false,
    )
}

private fun makeAdapterLinkFacts(
    link: LinkState,
    isInstalled: Boolean,
    isBinInPath: Boolean,
): TaskLinkFacts {
    return TaskLinkFacts(
        linkPath = LINK_FACTS_LINK,
        program = LINK_FACTS_PROGRAM,
        link = link,
        isInstalled = isInstalled,
        isBinInPath = isBinInPath,
    )
}

// Путь ссылки с созданной папкой ~/.local/bin.
private fun makeLinkFolder(fileSystem: FileSystem): Path {
    val link = fileSystem.getPath(LINK_FACTS_LINK)
    link.parent
        .createDirectories()
    return link
}
