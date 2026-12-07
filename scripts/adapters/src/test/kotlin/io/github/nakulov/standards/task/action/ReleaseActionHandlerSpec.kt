package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class ReleaseActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val token = mockk<GitHubToken> {
        every { find() } returns RELEASE_HANDLER_TOKEN
    }
    val download = mockk<Download>()
    val installation = mockk<TaskInstallation>()
    val handler = ReleaseActionHandler(
        token,
        download,
        installation,
    )

    given(name = "архив есть") {
        every { download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN) } returns makeReleaseArchive()
        justRun { installation.install(makeReleaseArchive()) }
        `when` {
            handler.perform(makeHandlerInstallRelease())
            then {
                verifySequence {
                    token.find()
                    download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN)
                    installation.install(makeReleaseArchive())
                }
            }
        }
    }

    given(name = "архива нет") {
        every { download.read(url = RELEASE_ARCHIVE_URL, token = RELEASE_HANDLER_TOKEN) } returns null
        shouldThrowWithMessageTest<TaskError.Failure>(message = NO_ARCHIVE_MESSAGE) {
            handler.perform(makeHandlerInstallRelease())
        }
    }
})
