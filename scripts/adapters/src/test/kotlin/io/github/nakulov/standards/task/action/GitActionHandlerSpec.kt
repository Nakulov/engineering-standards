package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.git.GitCommits
import io.github.nakulov.standards.task.git.GitRemote
import io.github.nakulov.standards.task.git.GitTags
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val commits = mockk<GitCommits>()
    val remote = mockk<GitRemote>()
    val savePlan = mockk<SavePlanHandler>()
    val archivePlans = mockk<ArchivePlansHandler>()
    val tags = mockk<GitTags>()
    val handler = GitActionHandler(
        commits = commits,
        remote = remote,
        savePlan = savePlan,
        archivePlans = archivePlans,
        tags = tags,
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

    given(name = "сохранение плана — обработчику плана") {
        justRun { savePlan.perform(makeNewPlanSave()) }
        `when` {
            handler.perform(makeNewPlanSave())
            then {
                verifySequence { savePlan.perform(makeNewPlanSave()) }
            }
        }
    }

    given(name = "уборка планов — обработчику уборки") {
        justRun { archivePlans.perform(makeHandlerArchive()) }
        `when` {
            handler.perform(makeHandlerArchive())
            then {
                verifySequence { archivePlans.perform(makeHandlerArchive()) }
            }
        }
    }

    given(name = "тег выпуска") {
        justRun {
            tags.pushReleaseTag(
                GIT_HANDLER_TAG,
                GIT_HANDLER_TAG_COMMIT,
                GIT_HANDLER_NOTES_FILE,
            )
        }
        `when` {
            handler.perform(makeGitHandlerReleaseTag())
            then {
                verifySequence {
                    tags.pushReleaseTag(
                        GIT_HANDLER_TAG,
                        GIT_HANDLER_TAG_COMMIT,
                        GIT_HANDLER_NOTES_FILE,
                    )
                }
            }
        }
    }
})
