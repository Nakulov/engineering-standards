package io.github.nakulov.standards.task.fact

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.WorktreeCopy
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val WORKTREE_MAIN = "/repo"
const val WORKTREE_SLUG = "task-scripts"
const val WORKTREE_COPY = "/repo/.worktrees/task-scripts"
const val WORKTREE_LIST = "/repo/.worktreeinclude"
const val WORKTREE_PROPERTIES = "/repo/local.properties"
const val WORKTREE_IDEA = "/repo/.idea"
const val WORKTREE_PROPERTIES_TEXT = "sdk.dir=/sdk\n"
const val WORKTREE_MISSING = "keys.txt"

// Файл, папка, шаблон, комментарий, исключение и путь, которого нет в основной папке.
const val WORKTREE_LIST_TEXT = "local.properties\n.idea/\n*.jks\n# ключи\n!.idea/workspace.xml\nkeys.txt\n"
const val WORKTREE_BRANCH = "task/13-task-scripts"

fun makeWorktreeFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

// Папка — состояние диска до чтения фактов.
fun makeWorktreeFolder(fileSystem: FileSystem, path: String): Path {
    return fileSystem.getPath(path)
        .createDirectories()
}

// Файл с текстом и папками над ним — состояние диска до чтения фактов.
fun makeWorktreeFile(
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

fun makeMainOnlyWorktrees(): List<String> {
    return listOf(WORKTREE_MAIN)
}

fun makeCopyWorktrees(): List<String> {
    return listOf(WORKTREE_MAIN, WORKTREE_COPY)
}

fun makeAbsentCopy(): WorktreeCopy {
    return WorktreeCopy(
        path = WORKTREE_COPY,
        isPresent = false,
        isRegistered = false,
        hasChanges = false,
    )
}

fun makeForeignCopy(): WorktreeCopy {
    return makePresentCopy(isRegistered = false, hasChanges = false)
}

fun makeCleanCopy(): WorktreeCopy {
    return makePresentCopy(isRegistered = true, hasChanges = false)
}

fun makeChangedCopy(): WorktreeCopy {
    return makePresentCopy(isRegistered = true, hasChanges = true)
}

fun makeWorktreeIncludedPaths(): List<String> {
    return listOf("local.properties", ".idea/x.xml")
}

fun makeNoIncludedFiles(): IncludedFiles {
    return IncludedFiles(paths = emptyList(), missing = emptyList())
}

fun makeListedIncludedFiles(): IncludedFiles {
    return IncludedFiles(paths = makeWorktreeIncludedPaths(), missing = listOf(WORKTREE_MISSING))
}

private fun makePresentCopy(isRegistered: Boolean, hasChanges: Boolean): WorktreeCopy {
    return WorktreeCopy(
        path = WORKTREE_COPY,
        isPresent = true,
        isRegistered = isRegistered,
        hasChanges = hasChanges,
    )
}
