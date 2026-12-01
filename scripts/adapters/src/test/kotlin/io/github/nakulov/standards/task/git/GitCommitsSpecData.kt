package io.github.nakulov.standards.task.git

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.task.shell.ShellResult
import java.nio.file.FileSystem
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val ROOT = "/repo"
const val MESSAGE_FILE = "/tmp/message.txt"
const val WORKING_FILE = "a.txt"
const val DELETED_FILE = "gone.txt"
const val GITHUB_FOLDER = ".github"
const val GITIGNORE_FILE = ".gitignore"
const val FIRST_COMMIT_MESSAGE = "Стандарт"
const val PLAN_FILE = "plans/p.md"
const val REMOVE_PLAN_MESSAGE = "Убрать план: П"
const val COMMIT_COPY = "/copy"
const val ADD_PLAN_MESSAGE = "Добавить план: Q"

// Репозиторий в памяти: a.txt есть в рабочей папке, gone.txt удалён — commitPaths добавляет в индекс только a.txt.
fun makeRepositoryFileSystem(): FileSystem {
    val fileSystem = Jimfs.newFileSystem(Configuration.unix())
    fileSystem.getPath(/* first = */ ROOT)
        .createDirectories()
        .resolve(/* other = */ WORKING_FILE)
        .writeText(text = "a\n")
    return fileSystem
}

fun makeCommitArgs(): List<String> {
    return listOf("commit", "--quiet", "--file", MESSAGE_FILE, "--", ":/a.txt", ":/gone.txt")
}

fun makeStatusArgs(): List<String> {
    return listOf("status", "--porcelain", "-z", "--no-renames", "--untracked-files=all")
}

// Вывод -z: изменён a.txt, переименование new.txt ← old.txt (две записи), новый c.txt.
fun makeStatusResult(): ShellResult {
    return ShellResult(code = 0, out = " M a.txt\u0000R  new.txt\u0000old.txt\u0000?? c.txt\u0000", err = "")
}

fun makeStatusFailure(): ShellResult {
    return ShellResult(code = 128, out = "", err = "fatal: not a git repository\n")
}
