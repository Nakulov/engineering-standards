package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.git.GitBranches
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitRepository
import io.github.nakulov.standards.task.git.GitWorktrees
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.throwables.shouldThrowWithMessage
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence
import kotlin.io.path.readText

class GitActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeHandlerFileSystem()
    val commits = mockk<GitCommits>()
    val remote = mockk<GitRemote>()
    val repository = mockk<GitRepository> {
        every { root() } returns HANDLER_ROOT
        every { commonDir() } returns PLAN_HANDLER_COMMON_DIR
    }
    val worktrees = mockk<GitWorktrees> {
        justRun { addWorktree(PLAN_HANDLER_TEMP, any()) }
        justRun { removeWorktree(PLAN_HANDLER_TEMP) }
    }
    val branches = mockk<GitBranches>()
    val handler = GitActionHandler(
        commits = commits,
        remote = remote,
        repository = repository,
        worktrees = worktrees,
        branches = branches,
        fileSystem = fileSystem,
    )

    given(name = "первый коммит") {
        justRun {
            commits.firstCommit(
                GIT_HANDLER_BRANCH,
                GIT_HANDLER_MESSAGE,
                makeGitHandlerPaths(),
            )
        }
        `when` {
            handler.perform(makeGitHandlerFirstCommit())
            then {
                verifySequence {
                    commits.firstCommit(
                        GIT_HANDLER_BRANCH,
                        GIT_HANDLER_MESSAGE,
                        makeGitHandlerPaths(),
                    )
                }
            }
        }
    }

    given(name = "отправка ветки") {
        justRun { remote.push(GIT_HANDLER_BRANCH) }
        `when` {
            handler.perform(makeGitHandlerPush())
            then {
                verifySequence { remote.push(GIT_HANDLER_BRANCH) }
            }
        }
    }

    given(name = "коммит путей") {
        justRun { commits.commitPaths(makeGitHandlerPaths(), GIT_HANDLER_MESSAGE_FILE) }
        `when` {
            handler.perform(makeGitHandlerCommit())
            then {
                verifySequence { commits.commitPaths(makeGitHandlerPaths(), GIT_HANDLER_MESSAGE_FILE) }
            }
        }
    }

    given(name = "ветки в origin нет — план добавлен") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
        justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
        every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
        `when` {
            handler.perform(makeNewPlanSave())
            then {
                makeHandlerPath(fileSystem, path = PLAN_HANDLER_COPY).readText() shouldBe PLAN_HANDLER_TEXT
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                    repository.root()
                    commits.hasChanges(PLAN_HANDLER_TEMP)
                    commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
                    remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                    worktrees.head(PLAN_HANDLER_TEMP)
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                }
            }
        }
    }

    given(name = "локальная отстала — план обновлён, локальная переведена") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE) }
        justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
        every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
        justRun { branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_HEAD) }
        `when` {
            handler.perform(makeBehindPlanSave())
            then {
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_REMOTE)
                    repository.root()
                    commits.hasChanges(PLAN_HANDLER_TEMP)
                    commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE)
                    remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                    worktrees.head(PLAN_HANDLER_TEMP)
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                    branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_HEAD)
                }
            }
        }
    }

    given(name = "план не изменился — коммита нет, локальная догоняет origin") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns false
        justRun { branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_REMOTE) }
        `when` {
            handler.perform(makeBehindPlanSave())
            then {
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_REMOTE)
                    repository.root()
                    commits.hasChanges(PLAN_HANDLER_TEMP)
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                    branches.moveBranch(PLAN_HANDLER_BRANCH, PLAN_HANDLER_REMOTE)
                }
            }
        }
    }

    given(name = "push упал — копия удалена") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
        every {
            remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
        } throws TaskError.Failure(message = PLAN_HANDLER_PUSH_FAILURE)
        `when` {
            shouldThrow<TaskError.Failure> {
                handler.perform(makeNewPlanSave())
            }
            then {
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                    repository.root()
                    commits.hasChanges(PLAN_HANDLER_TEMP)
                    commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
                    remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                }
            }
        }
    }

    given(name = "план сохранён, копия не удалилась — сбой с подсказкой, локальная не переводится") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_UPDATE_MESSAGE) }
        justRun { remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH) }
        every { worktrees.head(PLAN_HANDLER_TEMP) } returns PLAN_HANDLER_HEAD
        every {
            worktrees.removeWorktree(PLAN_HANDLER_TEMP)
        } throws TaskError.Failure(message = PLAN_HANDLER_REMOVE_FAILURE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = PLAN_COPY_LEFT_MESSAGE) {
            handler.perform(makeBehindPlanSave())
        }
    }

    // Причина — сбой push: сбой удаления копии не подменяет её.
    given(name = "push и удаление копии упали") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        justRun { commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE) }
        every {
            remote.pushHead(PLAN_HANDLER_TEMP, PLAN_HANDLER_BRANCH)
        } throws TaskError.Failure(message = PLAN_HANDLER_PUSH_FAILURE)
        val removeFailure = TaskError.Failure(message = PLAN_HANDLER_REMOVE_FAILURE)
        every { worktrees.removeWorktree(PLAN_HANDLER_TEMP) } throws removeFailure
        `when` {
            val error = shouldThrow<TaskError.Failure> {
                handler.perform(makeNewPlanSave())
            }
            then {
                error.message shouldBe PLAN_HANDLER_PUSH_FAILURE
                error.suppressed shouldHaveSize 1
                error.suppressed[0].message shouldBe PLAN_COPY_LEFT_MESSAGE
                error.suppressed[0].cause shouldBe removeFailure
            }
        }
    }

    given(name = "commitAll упал — копия удалена") {
        makeHandlerFile(
            fileSystem,
            path = PLAN_HANDLER_SOURCE,
            text = PLAN_HANDLER_TEXT,
        )
        every { commits.hasChanges(PLAN_HANDLER_TEMP) } returns true
        every {
            commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
        } throws TaskError.Failure(message = PLAN_HANDLER_COMMIT_FAILURE)
        `when` {
            shouldThrowWithMessage<TaskError.Failure>(message = PLAN_HANDLER_COMMIT_FAILURE) {
                handler.perform(makeNewPlanSave())
            }
            then {
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                    repository.root()
                    commits.hasChanges(PLAN_HANDLER_TEMP)
                    commits.commitAll(PLAN_HANDLER_TEMP, PLAN_HANDLER_ADD_MESSAGE)
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                }
            }
        }
    }

    given(name = "файла плана нет — не скопирован, копия удалена") {
        `when` {
            shouldThrowWithMessage<TaskError.Failure>(message = PLAN_NOT_COPIED_MESSAGE) {
                handler.perform(makeNewPlanSave())
            }
            then {
                verifySequence {
                    repository.commonDir()
                    worktrees.addWorktree(PLAN_HANDLER_TEMP, PLAN_HANDLER_DEV)
                    repository.root()
                    worktrees.removeWorktree(PLAN_HANDLER_TEMP)
                }
            }
        }
    }
})
