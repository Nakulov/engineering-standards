package io.github.nakulov.standards.task.install

import io.github.nakulov.standards.task.cli.Command
import io.github.nakulov.standards.task.cli.Console
import io.github.nakulov.standards.task.cli.TaskError

private const val REPOSITORY = "https://maven.pkg.github.com/Nakulov/engineering-standards"
private const val PACKAGES = "$REPOSITORY/io/github/nakulov/standards/task"
private const val NO_RELEASES = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
private val VERSION_TAG = Regex(pattern = "<version>([^<]+)</version>")

/**
 * `task update`: ставит последнюю опубликованную версию task, если она новее установленной или task не установлен.
 * Версии — `1.0.<номер>`, сравниваются по номеру: `1.0.10` новее `1.0.9`.
 */
class UpdateCommand(
    private val installation: TaskInstallation,
    private val token: GitHubToken,
    private val download: Download,
) : Command {

    override val usage: String = "— поставить последнюю версию task из GitHub Packages"

    override fun run(args: List<String>, console: Console) {
        if (args.isNotEmpty()) {
            throw TaskError.Failure(message = "task update — без аргументов")
        }
        val key = token.find()
        val latest = findLatest(key)
        val installed = installation.readVersion()
        if (installed != null && toNumber(installed) >= toNumber(latest)) {
            console.line(text = "task $installed — последняя версия")
            return
        }
        val archive = download.read(url = "$PACKAGES/$latest/task-$latest.zip", token = key)
            ?: throw TaskError.Failure(message = "нет архива task $latest в GitHub Packages")
        installation.install(archive)
        console.line(text = "task обновлён: ${installed ?: "не установлен"} → $latest")
    }

    private fun findLatest(key: String): String {
        val metadata = download.read(url = "$PACKAGES/maven-metadata.xml", token = key)
            ?: throw TaskError.Failure(message = NO_RELEASES)
        return VERSION_TAG.findAll(metadata.decodeToString())
            .map { match -> match.groupValues[1] }
            .maxByOrNull { version -> toNumber(version) }
            ?: throw TaskError.Failure(message = NO_RELEASES)
    }

    // Номер выпуска — последняя часть версии; локальная сборка 1.0.0 — младше любого выпуска.
    private fun toNumber(version: String): Int {
        return version.substringAfterLast(delimiter = '.')
            .toIntOrNull() ?: 0
    }
}
