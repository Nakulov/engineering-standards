package io.github.nakulov.standards.task.plan

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class PlanRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { findFileText(PLAN_PATH) } returns PLAN_TEXT
        every { findFileText(PLAN_PARTS_PATH) } returns ISSUE_PARTS_PARTS
        every { getTask(PLAN_ISSUE) } returns makeBacklogPlanTask()
        every { getIssueBody(PLAN_ISSUE) } returns ISSUE_PARTS_BODY
        every { getBranch(PLAN_BRANCH) } returns makeNewPlanBranch()
    }

    given(name = "план задачи #53") {
        `when` {
            val facts = makePlanRequest().collectPlanFacts(source)
            then {
                facts shouldBe makeNewPlanFacts()
                verifySequence {
                    source.getTask(PLAN_ISSUE)
                    source.getIssueBody(PLAN_ISSUE)
                    source.getBranch(PLAN_BRANCH)
                    source.findFileText(PLAN_PATH)
                    source.findFileText(PLAN_PARTS_PATH)
                }
            }
        }
    }
})
