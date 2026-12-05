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
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence
import kotlin.io.path.readText

class ArchivePlansHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val fileSystem = makeHandlerFileSystem()
    val commits = mockk<GitCommits>()
    val repository = mockk<GitRepository> {
        every { root() } returns HANDLER_ROOT
    }
    val handler = GitActionHandler(
        commits = commits,
        remote = mockk<GitRemote>(),
        repository = repository,
        worktrees = mockk<GitWorktrees>(),
        branches = mockk<GitBranches>(),
        fileSystem = fileSystem,
    )

    given(name = "план убран: копия в plans/done основной папки, затем коммит удаления") {
        makeHandlerFile(
            fileSystem,
            path = ARCHIVE_HANDLER_SOURCE,
            text = ARCHIVE_HANDLER_TEXT,
        )
        justRun { commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE) }
        `when` {
            handler.perform(makeHandlerArchive())
            then {
                makeHandlerPath(fileSystem, path = ARCHIVE_HANDLER_COPY).readText() shouldBe ARCHIVE_HANDLER_TEXT
                verifySequence {
                    repository.root()
                    commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE)
                }
            }
        }
    }

    given(name = "повтор: прежняя копия в plans/done перезаписана") {
        makeHandlerFile(
            fileSystem,
            path = ARCHIVE_HANDLER_SOURCE,
            text = ARCHIVE_HANDLER_TEXT,
        )
        makeHandlerFile(
            fileSystem,
            path = ARCHIVE_HANDLER_COPY,
            text = ARCHIVE_OLD_COPY_TEXT,
        )
        justRun { commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE) }
        `when` {
            handler.perform(makeHandlerArchive())
            then {
                makeHandlerPath(fileSystem, path = ARCHIVE_HANDLER_COPY).readText() shouldBe ARCHIVE_HANDLER_TEXT
                verifySequence {
                    repository.root()
                    commits.removeAndCommit(makeArchiveHandlerPaths(), ARCHIVE_HANDLER_MESSAGE)
                }
            }
        }
    }

    given(name = "два плана: оба скопированы в plans/done, один коммит удаления") {
        makeHandlerFile(
            fileSystem,
            path = ARCHIVE_HANDLER_SOURCE,
            text = ARCHIVE_HANDLER_TEXT,
        )
        makeHandlerFile(
            fileSystem,
            path = ARCHIVE_NOTES_SOURCE,
            text = ARCHIVE_NOTES_TEXT,
        )
        justRun { commits.removeAndCommit(makeTwoArchiveHandlerPaths(), ARCHIVE_TWO_PLANS_MESSAGE) }
        `when` {
            handler.perform(makeTwoPlansHandlerArchive())
            then {
                makeHandlerPath(fileSystem, path = ARCHIVE_HANDLER_COPY).readText() shouldBe ARCHIVE_HANDLER_TEXT
                makeHandlerPath(fileSystem, path = ARCHIVE_NOTES_COPY).readText() shouldBe ARCHIVE_NOTES_TEXT
                verifySequence {
                    repository.root()
                    commits.removeAndCommit(makeTwoArchiveHandlerPaths(), ARCHIVE_TWO_PLANS_MESSAGE)
                }
            }
        }
    }

    // Коммита нет: заглушки removeAndCommit нет — вызов упал бы другим сообщением.
    shouldThrowWithMessageTest<TaskError.Failure>(message = ARCHIVE_NOT_COPIED_MESSAGE) {
        handler.perform(makeHandlerArchive())
    }
})
