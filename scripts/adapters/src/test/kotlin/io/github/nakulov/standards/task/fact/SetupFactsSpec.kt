package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class SetupFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val repository = mockk<RepositorySetupFacts> {
        every { getRepositorySettings() } returns makeCommitMessagesSettingsFacts()
        every { getRulesets() } returns makeNoDevRulesetFacts()
    }
    val board = mockk<BoardSetupFacts> {
        every { getBoard() } returns makeLinkedBoardsFacts()
    }
    val facts = SetupFacts(repository = repository, board = board)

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
