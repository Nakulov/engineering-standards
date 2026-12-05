package io.github.nakulov.standards.task.done

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class DoneRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { findPullRequest(DONE_TASK_BRANCH) } returns makeMergedDonePullRequest()
        every { findPullRequest(DONE_FINAL_BRANCH) } returns makeMergedDonePullRequest()
        every { getTask(DONE_ISSUE) } returns makeClosedDoneTask()
        every { findLongBranch(DONE_ISSUE) } returns makeLongDoneBranch()
        every { getCopy(DONE_LONG_SLUG) } returns makeLongDoneCopy()
    }

    given(name = "не ветка задачи: только рабочая папка") {
        every { source.getWorkspace() } returns makeDevDoneWorkspace()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeDevDoneFacts()
                verifySequence { source.getWorkspace() }
            }
        }
    }

    given(name = "ветка задачи в основной папке") {
        every { source.getWorkspace() } returns makeTaskDoneWorkspace()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeLastDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(DONE_TASK_BRANCH)
                    source.getTask(DONE_ISSUE)
                }
            }
        }
    }

    given(name = "ветка задачи в своей копии") {
        every { source.getWorkspace() } returns makeTaskCopyDoneWorkspace()
        every { source.getTask(DONE_ISSUE) } returns makeOpenDoneTask()
        every { source.getCopy(DONE_TASK_SLUG) } returns makeOwnDoneCopy()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makePartOfCopyDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(DONE_TASK_BRANCH)
                    source.getTask(DONE_ISSUE)
                    source.getCopy(DONE_TASK_SLUG)
                }
            }
        }
    }

    given(name = "ветка long: не ветка final, long-ветку не ищем") {
        every { source.getWorkspace() } returns makeLongBranchDoneWorkspace()
        every { source.findPullRequest(DONE_LONG_BRANCH) } returns makeMergedDonePullRequest()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeLongBranchDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findPullRequest(DONE_LONG_BRANCH)
                    source.getTask(DONE_ISSUE)
                }
            }
        }
    }

    given(name = "ветка final в основной папке: long-ветка читается, копия нет") {
        every { source.getWorkspace() } returns makeFinalDoneWorkspace()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeFinalMainDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(DONE_ISSUE)
                    source.findPullRequest(DONE_FINAL_BRANCH)
                    source.getTask(DONE_ISSUE)
                }
            }
        }
    }

    given(name = "ветка final в копии без long-ветки: копия — по slug final") {
        every { source.getWorkspace() } returns makeFinalCopyDoneWorkspace()
        every { source.findLongBranch(DONE_ISSUE) } returns null
        every { source.getCopy(DONE_FINAL_SLUG) } returns makeLongDoneCopy()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeFinalCopyNoLongDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(DONE_ISSUE)
                    source.findPullRequest(DONE_FINAL_BRANCH)
                    source.getTask(DONE_ISSUE)
                    source.getCopy(DONE_FINAL_SLUG)
                }
            }
        }
    }

    given(name = "ветка final в копии long-ветки: копия — по slug long-ветки") {
        every { source.getWorkspace() } returns makeFinalCopyDoneWorkspace()
        `when` {
            val facts = DoneRequest.collectDoneFacts(source)
            then {
                facts shouldBe makeFinalCopyDoneFacts()
                verifySequence {
                    source.getWorkspace()
                    source.findLongBranch(DONE_ISSUE)
                    source.findPullRequest(DONE_FINAL_BRANCH)
                    source.getTask(DONE_ISSUE)
                    source.getCopy(DONE_LONG_SLUG)
                }
            }
        }
    }
})
