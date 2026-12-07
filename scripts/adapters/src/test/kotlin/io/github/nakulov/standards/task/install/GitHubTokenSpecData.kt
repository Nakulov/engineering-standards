package io.github.nakulov.standards.task.install

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.shell.ShellResult
import java.nio.file.FileSystem
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText

const val HOME = "/home/u"
const val GRADLE_TOKEN = "ghp_gradle"
const val GH_TOKEN = "gho_cli"
const val NO_TOKEN_MESSAGE = "нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties"
const val GRADLE_PROPERTIES = "$HOME/.gradle/gradle.properties"

fun makeTokenFileSystem(): FileSystem {
    return Jimfs.newFileSystem(Configuration.unix())
}

fun makeHome(fileSystem: FileSystem): Path {
    return fileSystem.getPath(HOME)
}

// gradle.properties с ключом Gradle среди других свойств.
fun makeHomeWithGradleKey(fileSystem: FileSystem): Path {
    return makeHomeWithProperties(fileSystem, text = "org.gradle.jvmargs=-Xmx1g\ngpr.user=u\ngpr.key=$GRADLE_TOKEN\n")
}

fun makeHomeWithoutGradleKey(fileSystem: FileSystem): Path {
    return makeHomeWithProperties(fileSystem, text = "gpr.user=u\n")
}

// Пробелы вокруг «=» — допустимый формат .properties.
fun makeHomeWithSpacedGradleKey(fileSystem: FileSystem): Path {
    return makeHomeWithProperties(fileSystem, text = "gpr.key = $GRADLE_TOKEN\n")
}

fun makeHomeWithEmptyGradleKey(fileSystem: FileSystem): Path {
    return makeHomeWithProperties(fileSystem, text = "gpr.key=\n")
}

fun makeTokenLaunch(home: Path): Launch {
    return Launch(
        directory = home,
        debug = false,
        home = home,
        path = "",
        tempDirectory = home,
        pluginRoot = home,
    )
}

fun makeGhTokenCommand(): List<String> {
    return listOf("gh", "auth", "token")
}

fun makeGhTokenResult(): ShellResult {
    return ShellResult(
        code = 0,
        out = "$GH_TOKEN\n",
        err = "",
    )
}

fun makeGhFailedResult(): ShellResult {
    return ShellResult(
        code = 1,
        out = "",
        err = "You are not logged into any GitHub hosts.\n",
    )
}

private fun makeHomeWithProperties(fileSystem: FileSystem, text: String): Path {
    val properties = fileSystem.getPath(GRADLE_PROPERTIES)
    properties.parent
        .createDirectories()
    properties.writeText(text)
    return fileSystem.getPath(HOME)
}
