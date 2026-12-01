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
            commits.commitPaths(paths = listOf("a.txt", "gone.txt"), messageFile = MESSAGE_FILE)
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
            commits.commitPaths(paths = listOf(element = "gone.txt"), messageFile = MESSAGE_FILE)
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
            commits.firstCommit(branch = "dev", message = "Стандарт", paths = listOf(".github", ".gitignore"))
            then {
                verifySequence {
                    command.read(args = listOf("symbolic-ref", "HEAD", "refs/heads/dev"))
                    command.read(args = listOf("add", "--", ".github", ".gitignore"))
                    command.read(args = listOf("commit", "--quiet", "--message", "Стандарт"))
                }
            }
        }
    }

    given(name = "удаление путей с коммитом") {
        every { command.read(args = any()) } returns ""
        `when` {
            commits.removeAndCommit(paths = listOf(element = "plans/p.md"), message = "Убрать план: П")
            then {
                verifySequence {
                    command.read(args = listOf("rm", "--quiet", "--", "plans/p.md"))
                    command.read(args = listOf("commit", "--quiet", "--message", "Убрать план: П"))
                }
            }
        }
    }

    given(name = "коммит всего в копии") {
        every { command.readIn(path = "/copy", args = any()) } returns ""
        `when` {
            commits.commitAll(path = "/copy", message = "Добавить план: Q")
            then {
                verifySequence {
                    command.readIn(path = "/copy", args = listOf("add", "--all"))
                    command.readIn(path = "/copy", args = listOf("commit", "--quiet", "--message", "Добавить план: Q"))
                }
            }
        }
    }

    shouldReturnTest(expected = listOf("a.txt", "new.txt", "c.txt")) {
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
            every { command.readIn(path = "/copy", args = listOf("status", "--porcelain")) } returns status
            commits.hasChanges(path = "/copy")
        }
    }
})
