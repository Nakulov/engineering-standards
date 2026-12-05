package io.github.nakulov.standards.task.start

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class StartRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeCleanStartWorkspace()
        every { getTask(START_ISSUE) } returns makeGroomedStartTask()
        every { getBranch(START_BRANCH) } returns makeAbsentStartBranch()
        every { getBranch(START_FROM) } returns makePushedFromBranch()
        every { getCopy(START_SLUG) } returns makeAbsentStartCopy()
        every { getIncludedFiles() } returns makeNoStartIncluded()
    }

    given(name = "ветка здесь: ни ветки --from, ни копии") {
        `when` {
            val facts = makeHereStartRequest().collectStartFacts(source)
            then {
                facts shouldBe makeNewStartFacts()
                verifySequence {
                    source.getWorkspace()
                    source.getTask(START_ISSUE)
                    source.getBranch(START_BRANCH)
                }
            }
        }
    }

    given(name = "ветка от long-ветки") {
        `when` {
            val facts = makeFromStartRequest().collectStartFacts(source)
            then {
                facts shouldBe makePushedFromFacts()
                verifySequence {
                    source.getWorkspace()
                    source.getTask(START_ISSUE)
                    source.getBranch(START_BRANCH)
                    source.getBranch(START_FROM)
                }
            }
        }
    }

    given(name = "ветка в копии") {
        `when` {
            val facts = makeCopyStartRequest().collectStartFacts(source)
            then {
                facts shouldBe makeNewEmptyCopyFacts()
                verifySequence {
                    source.getWorkspace()
                    source.getTask(START_ISSUE)
                    source.getBranch(START_BRANCH)
                    source.getCopy(START_SLUG)
                    source.getIncludedFiles()
                }
            }
        }
    }
})
