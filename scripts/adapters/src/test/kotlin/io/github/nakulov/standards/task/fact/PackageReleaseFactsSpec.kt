package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.install.Download
import io.github.nakulov.standards.task.install.GitHubToken
import io.github.nakulov.standards.task.install.TaskInstallation
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class PackageReleaseFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val token = mockk<GitHubToken> {
        every { find() } returns RELEASE_TOKEN
    }
    val download = mockk<Download>()
    val installation = mockk<TaskInstallation>()
    val facts = PackageReleaseFacts(
        token,
        download,
        installation,
    )

    shouldReturnTest(expected = makeInstalledUpdateFacts(), options = TestOptions(name = "версии и установленная")) {
        every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeReleaseMetadata()
        every { installation.readVersion() } returns RELEASE_INSTALLED
        facts.getUpdateFacts()
    }

    shouldReturnTest(expected = makeNotInstalledUpdateFacts(), options = TestOptions(name = "task не установлен")) {
        every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeReleaseMetadata()
        every { installation.readVersion() } returns null
        facts.getUpdateFacts()
    }

    shouldThrowWithMessageTest<TaskError.Failure>(
        NO_RELEASES_MESSAGE,
        options = TestOptions(name = "метаданных нет"),
    ) {
        every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns null
        facts.getUpdateFacts()
    }

    shouldThrowWithMessageTest<TaskError.Failure>(
        NO_RELEASES_MESSAGE,
        options = TestOptions(name = "версий нет"),
    ) {
        every { download.read(url = RELEASE_METADATA_URL, token = RELEASE_TOKEN) } returns makeEmptyReleaseMetadata()
        facts.getUpdateFacts()
    }
})
