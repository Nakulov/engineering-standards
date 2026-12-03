package io.github.nakulov.standards.task.action

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.action.FileAction
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val HANDLER_ROOT = "/repo"
const val HANDLER_TEMPLATE = ".github/ISSUE_TEMPLATE/bug.md"
const val HANDLER_TEMPLATE_PATH = "/repo/.github/ISSUE_TEMPLATE/bug.md"
const val HANDLER_GITHUB_PATH = "/repo/.github"
const val HANDLER_GITIGNORE = ".gitignore"
const val HANDLER_GITIGNORE_PATH = "/repo/.gitignore"
const val HANDLER_CONTENT = "build/\n"
const val HANDLER_OLD_CONTENT = "*.log\n"
const val HANDLER_LINK = "/home/u/.local/bin/task"
const val HANDLER_BIN = "/home/u/.local/bin"
const val HANDLER_TARGET = "/home/u/.local/share/engineering-standards/task/bin/task"
const val HANDLER_OLD_WRAPPER = "#!/bin/bash\n# engineering-standards task-wrapper\nexec true\n"
const val TEMPLATE_NOT_WRITTEN_MESSAGE = "/repo/.github/ISSUE_TEMPLATE/bug.md: не записан — проверьте права на " +
    "/repo/.github/ISSUE_TEMPLATE"
const val LINK_NOT_WRITTEN_MESSAGE = "/home/u/.local/bin/task: не записан — проверьте права на /home/u/.local/bin"

fun makeHandlerFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

// Файл с текстом и папками над ним — состояние диска до действия.
fun makeHandlerFile(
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

fun makeHandlerPath(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
}

fun makeTemplateWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = HANDLER_TEMPLATE,
        content = HANDLER_CONTENT,
        state = "нет",
    )
}

fun makeGitignoreWrite(): FileAction.WriteFile {
    return FileAction.WriteFile(
        path = HANDLER_GITIGNORE,
        content = HANDLER_CONTENT,
        state = "общий блок отличается от стандарта",
    )
}

fun makeHandlerNewLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = HANDLER_LINK,
        target = HANDLER_TARGET,
        isReplacingWrapper = false,
    )
}

fun makeHandlerWrapperLink(): FileAction.LinkFile {
    return FileAction.LinkFile(
        link = HANDLER_LINK,
        target = HANDLER_TARGET,
        isReplacingWrapper = true,
    )
}
