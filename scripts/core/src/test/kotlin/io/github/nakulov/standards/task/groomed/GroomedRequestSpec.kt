package io.github.nakulov.standards.task.groomed

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GroomedRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { getTask(GROOMED_ISSUE) } returns makeBacklogGroomedTask()
    }

    given(name = "задача #205") {
        `when` {
            val facts = GroomedRequest(issue = GROOMED_ISSUE).collectGroomedFacts(source)
            then {
                facts shouldBe makeBacklogGroomedFacts()
                verifySequence { source.getTask(GROOMED_ISSUE) }
            }
        }
    }
})
