package io.github.nakulov.standards.task.release

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class ReleaseRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { getReleaseHistory() } returns makeReleaseHistory(lastTag = RELEASE_LAST_TAG)
        every { getCheckState(RELEASE_COMMIT) } returns CheckState.SUCCESS
        every { findFileText(RELEASE_NOTES_PATH) } returns RELEASE_NOTES
    }

    shouldReturnTest(expected = makeReadyFacts()) {
        makeReleaseRequest().collectReleaseFacts(source)
    }
})
