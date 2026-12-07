package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.ReleaseFactSource
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.github.nakulov.standards.task.update.UpdateFacts
import jakarta.inject.Inject

private const val REPOSITORY = "https://maven.pkg.github.com/Nakulov/engineering-standards"
private const val NO_RELEASES = "в GitHub Packages нет версий task — опубликуйте: слияние в dev"
private val VERSION_TAG = Regex(pattern = "<version>([^<]+)</version>")

/**
 * Версии task: опубликованные — из `maven-metadata.xml` GitHub Packages с токеном [GitHubToken], установленная — из
 * [TaskInstallation]. Нет токена, ответа или ни одной версии — сбой: решать по неполным фактам нельзя.
 */
class PackageReleaseFacts
@Inject constructor(
    private val token: GitHubToken,
    private val download: Download,
    private val installation: TaskInstallation,
) : ReleaseFactSource {

    companion object {

        const val PACKAGES = "$REPOSITORY/io/github/nakulov/standards/task"
    }

    override fun getUpdateFacts(): UpdateFacts {
        val key = token.find()
        val metadata = download.read(url = "$PACKAGES/maven-metadata.xml", token = key)
            ?: throw TaskError.Failure(message = NO_RELEASES)
        val versions = VERSION_TAG.findAll(metadata.decodeToString())
            .map { match -> match.groupValues[1] }
            .toList()
        if (versions.isEmpty()) throw TaskError.Failure(message = NO_RELEASES)
        return UpdateFacts(installed = installation.readVersion(), versions = versions)
    }
}
