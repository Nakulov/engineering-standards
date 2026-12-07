package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.ReleaseAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.fact.PackageReleaseFacts
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import jakarta.inject.Inject

/**
 * Выполнение действий области релизов. Новый тип [ReleaseAction] — ветка здесь и случай в спеке. Токен читается
 * заново: факты и выполнение — разные вызовы, и токен не хранится между ними.
 */
class ReleaseActionHandler
@Inject constructor(
    private val token: GitHubToken,
    private val download: Download,
    private val installation: TaskInstallation,
) {

    fun perform(action: ReleaseAction) {
        when (action) {
            is ReleaseAction.InstallRelease -> install(action)
        }
    }

    private fun install(action: ReleaseAction.InstallRelease) {
        val key = token.find()
        val version = action.version
        val archive = download.read(url = "${PackageReleaseFacts.PACKAGES}/$version/task-$version.zip", token = key)
            ?: throw TaskError.Failure(message = "нет архива task $version в GitHub Packages")
        installation.install(archive)
    }
}
