package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class FinalRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { getWorkspace() } returns makeLongWorkspace()
        every { findLongBranch(FINAL_ISSUE) } returns makeFinalLongBranch()
        every { getBranch(FINAL_BRANCH) } returns makeNewFinalBranch()
        every { findPullRequest(FINAL_BRANCH) } returns null
        every { getTask(FINAL_ISSUE) } returns makeFinalTask()
        every { getBranchAddedPaths(FINAL_LONG_REF, FINAL_ADDED_BASE) } returns listOf(FINAL_PLAN_PATH, "README.md")
        every { findFileText(FINAL_PLAN_PATH) } returns FINAL_PLAN_TEXT
        every { findFileText(FINAL_BODY_PATH) } returns FINAL_TEXT
    }

    given(name = "запуск не из long и не из final: только рабочая папка") {
        every { source.getWorkspace() } returns makeDevWorkspace()
        `when` {
            val facts = makeFinalRequest().collectFinalFacts(source)
            then {
                facts shouldBe makeDevFinalFacts()
                verifySequence { source.getWorkspace() }
            }
        }
    }

    given(name = "из final нет long-ветки: рабочая папка и поиск long") {
        every { source.getWorkspace() } returns makeFinalWorkspaceOnFinal()
        every { source.findLongBranch(FINAL_ISSUE) } returns null
        `when` {
            val facts = makeFinalRequest().collectFinalFacts(source)
            then {
                facts shouldBe makeNoLongFinalFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(FINAL_ISSUE)
                }
            }
        }
    }

    given(name = "первый запуск из long: final нет, планы — из origin/long, только файлы plans/") {
        `when` {
            val facts = makeFinalRequest().collectFinalFacts(source)
            then {
                facts shouldBe makeFirstFinalFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(FINAL_ISSUE)
                    source.getBranch(FINAL_BRANCH)
                    source.findPullRequest(FINAL_BRANCH)
                    source.getTask(FINAL_ISSUE)
                    source.getBranchAddedPaths(FINAL_LONG_REF, FINAL_ADDED_BASE)
                    source.findFileText(FINAL_PLAN_PATH)
                    source.findFileText(FINAL_BODY_PATH)
                }
            }
        }
    }

    given(name = "повтор из final: планы — из локальной final, PR открыт") {
        every { source.getWorkspace() } returns makeFinalWorkspaceOnFinal()
        every { source.getBranch(FINAL_BRANCH) } returns makeLocalFinalBranch()
        every { source.findPullRequest(FINAL_BRANCH) } returns makeOpenFinalPullRequest()
        every { source.getBranchAddedPaths(FINAL_BRANCH, FINAL_ADDED_BASE) } returns emptyList()
        `when` {
            val facts = makeFinalRequest().collectFinalFacts(source)
            then {
                facts shouldBe makeRepeatFinalFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(FINAL_ISSUE)
                    source.getBranch(FINAL_BRANCH)
                    source.findPullRequest(FINAL_BRANCH)
                    source.getTask(FINAL_ISSUE)
                    source.getBranchAddedPaths(FINAL_BRANCH, FINAL_ADDED_BASE)
                    source.findFileText(FINAL_BODY_PATH)
                }
            }
        }
    }

    given(name = "из long, final только в origin: планы — из origin/task/13-final") {
        every { source.getBranch(FINAL_BRANCH) } returns makeRemoteFinalBranch()
        every { source.getBranchAddedPaths(FINAL_REMOTE_BRANCH, FINAL_ADDED_BASE) } returns emptyList()
        `when` {
            val facts = makeFinalRequest().collectFinalFacts(source)
            then {
                facts shouldBe makeRemoteFinalFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(FINAL_ISSUE)
                    source.getBranch(FINAL_BRANCH)
                    source.findPullRequest(FINAL_BRANCH)
                    source.getTask(FINAL_ISSUE)
                    source.getBranchAddedPaths(FINAL_REMOTE_BRANCH, FINAL_ADDED_BASE)
                    source.findFileText(FINAL_BODY_PATH)
                }
            }
        }
    }
})
