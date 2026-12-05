package io.github.nakulov.standards.task.pr

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class PrRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeTaskPrWorkspace()
        every { findPullRequest(PR_BRANCH) } returns null
        every { getBranch(PR_BRANCH) } returns makeNoBasePrBranch()
        every { getAddedPaths(PR_ADDED_BASE) } returns makeAddedPrPaths()
        every { findFileText(PR_PLAN_PATH) } returns PR_PLAN_TEXT
        every { findFileText(PR_UNTITLED_PLAN_PATH) } returns PR_UNTITLED_PLAN_TEXT
        every { findFileText(PR_BODY_PATH) } returns PR_TEXT
        every { getTask(PR_ISSUE) } returns makePrTask()
    }

    given(name = "не ветка задачи: только рабочая папка") {
        every { source.getWorkspace() } returns makeDevPrWorkspace()
        `when` {
            val facts = makePrPublishRequest().collectPrFacts(source)
            then {
                facts shouldBe makeDevPrFacts()
                verifySequence { source.getWorkspace() }
            }
        }
    }

    given(name = "long-ветка: только рабочая папка") {
        every { source.getWorkspace() } returns makeLongPrWorkspace()
        `when` {
            val facts = makePrPublishRequest().collectPrFacts(source)
            then {
                facts shouldBe makeLongPrFacts()
                verifySequence { source.getWorkspace() }
            }
        }
    }

    given(name = "первый PR в dev: планы ветки и текст PR") {
        `when` {
            val facts = makePrPublishRequest().collectPrFacts(source)
            then {
                facts shouldBe makeFirstPrFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(PR_BRANCH)
                    source.getBranch(PR_BRANCH)
                    source.getAddedPaths(PR_ADDED_BASE)
                    source.findFileText(PR_PLAN_PATH)
                    source.findFileText(PR_UNTITLED_PLAN_PATH)
                    source.findFileText(PR_BODY_PATH)
                }
            }
        }
    }

    given(name = "--part: планы не читаются") {
        every { source.findPullRequest(PR_BRANCH) } returns makeOpenPrPullRequest()
        `when` {
            val facts = makePartPrRequest().collectPrFacts(source)
            then {
                facts shouldBe makePartPrFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(PR_BRANCH)
                    source.getBranch(PR_BRANCH)
                    source.findFileText(PR_BODY_PATH)
                }
            }
        }
    }

    given(name = "ветка от long-ветки: база — long-ветка, планы не читаются") {
        every { source.getWorkspace() } returns makeBlockPrWorkspace()
        every { source.findPullRequest(PR_BLOCK_BRANCH) } returns null
        every { source.getBranch(PR_BLOCK_BRANCH) } returns makeBlockPrBranch()
        `when` {
            val facts = makePrPublishRequest().collectPrFacts(source)
            then {
                facts shouldBe makeBlockPrFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(PR_BLOCK_BRANCH)
                    source.getBranch(PR_BLOCK_BRANCH)
                    source.findFileText(PR_BODY_PATH)
                }
            }
        }
    }

    given(name = "--ready без PR: задача не читается") {
        `when` {
            val facts = makeReadyPrRequest().collectPrFacts(source)
            then {
                facts shouldBe makeReadyNoPullRequestFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(PR_BRANCH)
                }
            }
        }
    }

    given(name = "--ready с открытым PR: задача читается") {
        every { source.findPullRequest(PR_BRANCH) } returns makeOpenPrPullRequest()
        `when` {
            val facts = makeReadyPrRequest().collectPrFacts(source)
            then {
                facts shouldBe makeReadyClosingFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(PR_BRANCH)
                    source.getTask(PR_ISSUE)
                }
            }
        }
    }
})
