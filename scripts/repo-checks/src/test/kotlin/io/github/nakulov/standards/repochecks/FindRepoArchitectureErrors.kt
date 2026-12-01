package io.github.nakulov.standards.repochecks

import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

private const val BUILD = "build.gradle.kts"

// Вне стандарта: функция читает файлы репозитория прямо в тесте, без интерфейса — проверяются файлы, а не код.
// Сборка модуля: scripts/build.gradle.kts — у :scripts, scripts/<папка>/build.gradle.kts — у :<папка>.
fun findRepoArchitectureErrors(): List<String> {
    val root = RepoRoot.path
    val scripts = root.resolve(/* other = */ "scripts")
    val nested = scripts.listDirectoryEntries()
        .filter { dir ->
            dir.resolve(/* other = */ BUILD)
                .isRegularFile()
        }
        .associate { dir ->
            ":${dir.name}" to dir.resolve(/* other = */ BUILD)
                .readText()
        }
    val scriptsBuild = scripts.resolve(/* other = */ BUILD)
        .readText()
    return findArchitectureErrors(
        architecture = scripts.resolve(/* other = */ "ARCHITECTURE.md")
            .readText(),
        settings = root.resolve(/* other = */ "modules.settings.gradle.kts")
            .readText(),
        builds = nested + (":scripts" to scriptsBuild),
    )
}
