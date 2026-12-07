package io.github.nakulov.standards.task.install

import io.github.nakulov.standards.task.cli.Launch
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.shell.Shell
import jakarta.inject.Inject
import kotlin.io.path.isRegularFile
import kotlin.io.path.readLines

private const val GRADLE_PROPERTIES = ".gradle/gradle.properties"
private const val GPR_KEY = "gpr.key"
private const val NO_TOKEN = "нет токена GitHub — gh auth login или gpr.key в ~/.gradle/gradle.properties"

/**
 * Токен GitHub для GitHub Packages: `gpr.key` из `~/.gradle/gradle.properties` — тот же, что берёт сборка Gradle,
 * иначе токен `gh auth token`. Нет ни того, ни другого — [TaskError.Failure] с подсказкой.
 */
class GitHubToken
@Inject constructor(
    private val launch: Launch,
    private val shell: Shell,
) {

    fun find(): String {
        val gradleKey = findGradleKey()
        if (gradleKey != null) return gradleKey
        val result = shell.run(command = listOf("gh", "auth", "token"))
        val token = result.out
            .trim()
        if (result.code != 0 || token.isEmpty()) {
            throw TaskError.Failure(message = NO_TOKEN)
        }
        return token
    }

    // Формат .properties допускает пробелы вокруг «=»; пустой gpr.key — как нет ключа: дальше токен gh.
    private fun findGradleKey(): String? {
        val properties = launch.home.resolve(GRADLE_PROPERTIES)
        if (!properties.isRegularFile()) {
            return null
        }
        return properties.readLines()
            .map { line -> line.split('=', limit = 2) }
            .firstOrNull { parts -> parts.size == 2 && parts[0].trim() == GPR_KEY }
            ?.get(index = 1)
            ?.trim()
            ?.takeIf { value -> value.isNotEmpty() }
    }
}
