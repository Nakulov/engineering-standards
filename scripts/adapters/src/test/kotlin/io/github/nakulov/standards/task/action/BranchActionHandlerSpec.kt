package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitBranchBase
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitWorktrees
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class BranchActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val branches = mockk<GitBranches>()
    val worktrees = mockk<GitWorktrees>()
    val remote = mockk<GitRemote>()
    val branchBase = mockk<GitBranchBase>()
    val handler = BranchActionHandler(
        branches = branches,
        worktrees = worktrees,
        remote = remote,
        branchBase = branchBase,
    )

    given(name = "новая ветка здесь") {
        justRun { branches.createBranch(START_HANDLER_BRANCH, START_HANDLER_BASE) }
        `when` {
            handler.perform(makeHandlerBranchCreate())
            then {
                verifySequence { branches.createBranch(START_HANDLER_BRANCH, START_HANDLER_BASE) }
            }
        }
    }

    given(name = "новая ветка сразу в копии") {
        justRun {
            worktrees.addBranchWorktree(
                START_HANDLER_COPY,
                START_HANDLER_BRANCH,
                START_HANDLER_BASE,
            )
        }
        `when` {
            handler.perform(makeHandlerCopyBranchCreate())
            then {
                verifySequence {
                    worktrees.addBranchWorktree(
                        START_HANDLER_COPY,
                        START_HANDLER_BRANCH,
                        START_HANDLER_BASE,
                    )
                }
            }
        }
    }

    given(name = "переключение на ветку") {
        justRun { branches.switchTo(START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerBranchSwitch())
            then {
                verifySequence { branches.switchTo(START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "слияние long-ветки прошло") {
        every { branches.merge(MERGE_HANDLER_REF) } returns true
        `when` {
            handler.perform(makeHandlerMerge())
            then {
                verifySequence { branches.merge(MERGE_HANDLER_REF) }
            }
        }
    }

    shouldThrowWithMessageTest<TaskError.Refusal>(message = MERGE_HANDLER_REFUSAL) {
        every { branches.merge(MERGE_HANDLER_REF) } returns false
        handler.perform(makeHandlerMerge())
    }

    given(name = "перемотка здесь") {
        justRun { remote.fastForward(START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerFastForward())
            then {
                verifySequence { remote.fastForward(START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "перемотка в копии") {
        justRun { remote.fastForwardIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerCopyFastForward())
            then {
                verifySequence { remote.fastForwardIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "копия на существующей ветке") {
        justRun { worktrees.addWorktreeOn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerCopyAdd())
            then {
                verifySequence { worktrees.addWorktreeOn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "своя копия — на ветку") {
        justRun { worktrees.switchIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerCopySwitch())
            then {
                verifySequence { worktrees.switchIn(START_HANDLER_COPY, START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "база ветки") {
        justRun { branchBase.setBase(START_HANDLER_BRANCH, START_HANDLER_LONG) }
        `when` {
            handler.perform(makeHandlerBaseSet())
            then {
                verifySequence { branchBase.setBase(START_HANDLER_BRANCH, START_HANDLER_LONG) }
            }
        }
    }

    given(name = "dev до свежего origin/dev") {
        justRun { remote.fetch() }
        justRun { branches.updateDev() }
        `when` {
            handler.perform(BranchAction.UpdateDev)
            then {
                verifySequence {
                    remote.fetch()
                    branches.updateDev()
                }
            }
        }
    }

    given(name = "копия — на свежий origin/dev") {
        justRun { remote.fetch() }
        justRun { branches.detach(START_HANDLER_BASE) }
        `when` {
            handler.perform(BranchAction.DetachCopy)
            then {
                verifySequence {
                    remote.fetch()
                    branches.detach(START_HANDLER_BASE)
                }
            }
        }
    }

    given(name = "удаление локальной ветки") {
        justRun { branches.deleteBranch(START_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeHandlerBranchDelete())
            then {
                verifySequence { branches.deleteBranch(START_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "удаление ветки в origin") {
        justRun { remote.deleteRemoteBranch(START_HANDLER_LONG) }
        `when` {
            handler.perform(makeHandlerRemoteDelete())
            then {
                verifySequence { remote.deleteRemoteBranch(START_HANDLER_LONG) }
            }
        }
    }

    given(name = "удаление своей копии") {
        justRun { worktrees.removeWorktree(START_HANDLER_COPY) }
        `when` {
            handler.perform(makeHandlerCopyRemove())
            then {
                verifySequence { worktrees.removeWorktree(START_HANDLER_COPY) }
            }
        }
    }
})
