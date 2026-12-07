package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class RepositoryFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val initialBranch = mockk<RepositoryBranchFacts> {
        every { getInitialBranch() } returns makeBareMainFacts()
    }
    val setup = mockk<SetupFacts> {
        every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
        every { getRulesets() } returns makeNoDevRulesetFacts()
        every { getBoard() } returns makeLinkedBoardsFacts()
    }
    val facts = RepositoryFacts(initialBranch = initialBranch, setup = setup)

    shouldReturnTest(expected = makeBareMainFacts()) {
        facts.getInitialBranch()
    }

    shouldReturnTest(expected = makeCommitMessagesSettingsFacts()) {
        facts.getRepositorySettings()
    }

    shouldReturnTest(expected = makeNoDevRulesetFacts()) {
        facts.getRulesets()
    }

    shouldReturnTest(expected = makeLinkedBoardsFacts()) {
        facts.getBoard()
    }
})
