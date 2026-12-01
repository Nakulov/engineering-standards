package io.github.nakulov.standards.task.git

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class GitCommitsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val command = mockk<GitCommand>()
    val repository = mockk<GitRepository> {
        every { root() } returns ROOT
    }
    val commits = GitCommits(
        command,
        repository,
        fileSystem = makeRepositoryFileSystem(),
    )

    given(name = "коммит путей: удалённый файл в индекс не добавляется") {
        every { command.read(args = any()) } returns ""
        `when` {
            commits.commitPaths(paths = listOf(WORKING_FILE, DELETED_FILE), messageFile = MESSAGE_FILE)
            then {
                verifySequence {
                    repository.root()
                    command.read(args = listOf("add", "--", ":/a.txt"))
                    command.read(makeCommitArgs())
                }
            }
        }
    }

    given(name = "коммит только удалённых путей: без add") {
        every { command.read(args = any()) } returns ""
        `when` {
            commits.commitPaths(paths = listOf(element = DELETED_FILE), messageFile = MESSAGE_FILE)
            then {
                verifySequence {
                    repository.root()
                    command.read(args = listOf("commit", "--quiet", "--file", MESSAGE_FILE, "--", ":/gone.txt"))
                }
            }
        }
    }

    given(name = "первый коммит пустого репозитория") {
        every { command.read(args = any()) } returns ""
        `when` {
            commits.firstCommit(
                branch = "dev",
                message = FIRST_COMMIT_MESSAGE,
                paths = listOf(GITHUB_FOLDER, GITIGNORE_FILE),
            )
            then {
                verifySequence {
                    command.read(args = listOf("symbolic-ref", "HEAD", "refs/heads/dev"))
                    command.read(args = listOf("add", "--", GITHUB_FOLDER, GITIGNORE_FILE))
                    command.read(args = listOf("commit", "--quiet", "--message", FIRST_COMMIT_MESSAGE))
                }
            }
        }
    }

    given(name = "удаление путей с коммитом") {
        every { command.read(args = any()) } returns ""
        `when` {
            commits.removeAndCommit(paths = listOf(element = PLAN_FILE), message = REMOVE_PLAN_MESSAGE)
            then {
                verifySequence {
                    command.read(args = listOf("rm", "--quiet", "--", PLAN_FILE))
                    command.read(args = listOf("commit", "--quiet", "--message", REMOVE_PLAN_MESSAGE))
                }
            }
        }
    }

    given(name = "коммит всего в копии") {
        every { command.readIn(path = COMMIT_COPY, args = any()) } returns ""
        `when` {
            commits.commitAll(path = COMMIT_COPY, message = ADD_PLAN_MESSAGE)
            then {
                verifySequence {
                    command.readIn(path = COMMIT_COPY, args = listOf("add", "--all"))
                    command.readIn(
                        path = COMMIT_COPY,
                        args = listOf("commit", "--quiet", "--message", ADD_PLAN_MESSAGE),
                    )
                }
            }
        }
    }

    shouldReturnTest(expected = listOf(WORKING_FILE, "new.txt", "c.txt")) {
        every { command.execute(makeStatusArgs()) } returns makeStatusResult()
        commits.changedPaths()
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = "git status: fatal: not a git repository") {
        every { command.execute(makeStatusArgs()) } returns makeStatusFailure()
        commits.changedPaths()
    }

    withGivens(
        nameFn = { given -> "status копии «${given.arg1}»" },
        case(arg1 = "M a.txt", arg2 = true),
        case(arg1 = "", arg2 = false),
    ) { status, expected ->
        shouldReturnTest(expected) {
            every { command.readIn(path = COMMIT_COPY, args = listOf("status", "--porcelain")) } returns status
            commits.hasChanges(path = COMMIT_COPY)
        }
    }
})
