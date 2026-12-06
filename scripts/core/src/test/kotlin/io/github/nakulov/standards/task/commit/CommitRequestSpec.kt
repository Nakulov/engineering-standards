package io.github.nakulov.standards.task.commit

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class CommitRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { findFileText(COMMIT_MESSAGE_PATH) } returns COMMIT_TEXT
        every { getAddedPaths(COMMIT_ADDED_BASE) } returns makeCommitAddedPaths()
        every { getWorkspace() } returns makeCommitWorkspace()
    }

    given(name = "файл сообщения есть: план ветки и изменённые пути") {
        `when` {
            val facts = makeCommitRequest().collectCommitFacts(source)
            then {
                facts shouldBe makeCollectedCommitFacts()
                verifySequence {
                    source.findFileText(COMMIT_MESSAGE_PATH)
                    source.getAddedPaths(COMMIT_ADDED_BASE)
                    source.getWorkspace()
                }
            }
        }
    }

    given(name = "файла сообщения нет: других чтений нет") {
        every { source.findFileText(COMMIT_MESSAGE_PATH) } returns null
        `when` {
            val facts = makeCommitRequest().collectCommitFacts(source)
            then {
                facts shouldBe makeNoMessageCommitFacts()
                verifySequence { source.findFileText(COMMIT_MESSAGE_PATH) }
            }
        }
    }
})
