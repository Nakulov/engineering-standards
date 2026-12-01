package io.github.nakulov.standards.setup

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.writeText

const val LINK_HOME = "/home/u"
const val PROGRAM_PATH = "$LINK_HOME/.local/share/engineering-standards/task/bin/task"
const val LINK_PATH = "$LINK_HOME/.local/bin/task"
const val PATH_WITH_BIN = "$LINK_HOME/.local/bin:/usr/bin"
const val PATH_WITHOUT_BIN = "/usr/bin"
const val OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
const val FOREIGN_TASK = "#!/bin/sh\necho go-task\n"
const val NOT_INSTALLED_TEXT = "task не установлен — в клоне стандарта: ./gradlew :scripts:installDist"
const val LINK_ADDED_TEXT = "ссылка поставлена — запись вне репозитория, одна на машину"
const val WRAPPER_REPLACED_TEXT = "обёртка заменена ссылкой — запись вне репозитория, одна на машину"
const val NO_LINK_TEXT = "ссылки нет — task из терминала не найдётся, поставит setup"
const val OLD_WRAPPER_TEXT = "обёртка прошлой версии — setup заменит её ссылкой"
const val LINKED_TEXT = "ссылка на установленный task"
const val FOREIGN_TEXT = "чужая программа, не трогаю — task из терминала: $PROGRAM_PATH"
const val NOT_WRITTEN_MESSAGE = "~/.local/bin/task: не записана — проверьте права на ~/.local/bin"

fun makeLinkFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

fun makeNotInstalledHome(fileSystem: FileSystem): Path {
    return fileSystem.getPath(LINK_HOME)
}

// Установленный task без ссылки.
fun makeInstalledHome(fileSystem: FileSystem): Path {
    val program = fileSystem.getPath(PROGRAM_PATH)
    program.parent
        .createDirectories()
    program.writeText(text = "#!/bin/sh\n")
    return fileSystem.getPath(LINK_HOME)
}

fun makeLinkedHome(fileSystem: FileSystem): Path {
    val home = makeInstalledHome(fileSystem)
    makeLinkFolder(fileSystem)
        .createSymbolicLinkPointingTo(fileSystem.getPath(PROGRAM_PATH))
    return home
}

// Обёртка bash прошлых версий setup — с меткой.
fun makeOldWrapperHome(fileSystem: FileSystem): Path {
    val home = makeInstalledHome(fileSystem)
    makeLinkFolder(fileSystem)
        .writeText(OLD_WRAPPER)
    return home
}

// Чужой task (например go-task) — файл без метки.
fun makeForeignTaskHome(fileSystem: FileSystem): Path {
    val home = makeInstalledHome(fileSystem)
    makeLinkFolder(fileSystem)
        .writeText(FOREIGN_TASK)
    return home
}

// Чужая ссылка — на программу вне установки.
fun makeForeignLinkHome(fileSystem: FileSystem): Path {
    val home = makeInstalledHome(fileSystem)
    makeLinkFolder(fileSystem)
        .createSymbolicLinkPointingTo(fileSystem.getPath(/* first = */ "/opt/homebrew/bin/task"))
    return home
}

// ~/.local/bin — файл: папку ссылки не создать.
fun makeFileBinHome(fileSystem: FileSystem): Path {
    val home = makeInstalledHome(fileSystem)
    val bin = fileSystem.getPath(LINK_PATH)
        .parent
    bin.parent
        .createDirectories()
    bin.writeText(text = "")
    return home
}

fun makeProgramPath(fileSystem: FileSystem): Path {
    return fileSystem.getPath(PROGRAM_PATH)
}

fun makeLinkFinding(status: Finding.Status, text: String): Finding {
    return Finding(
        status = status,
        area = "машина",
        text = "~/.local/bin/task: $text",
    )
}

fun makePathNote(): Finding {
    val text = "~/.local/bin нет в PATH — добавьте в ~/.zshrc: export PATH=\"\$HOME/.local/bin:\$PATH\""
    return Finding(
        status = Finding.Status.NOTE,
        area = "машина",
        text = text,
    )
}

// Путь ссылки с созданной папкой ~/.local/bin.
private fun makeLinkFolder(fileSystem: FileSystem): Path {
    val link = fileSystem.getPath(LINK_PATH)
    link.parent
        .createDirectories()
    return link
}
