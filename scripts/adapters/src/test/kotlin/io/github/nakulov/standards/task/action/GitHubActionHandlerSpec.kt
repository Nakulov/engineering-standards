package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.Issues
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class GitHubActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val issues = mockk<Issues> {
        every { nodeId(ISSUE) } returns NODE_ID
    }
    val board = mockk<Board> {
        every { item(issue = ISSUE, nodeId = NODE_ID) } returns makeItem()
    }
    val gitHub = mockk<GitHub>()
    val repositorySetup = mockk<RepositorySetupActionHandler>()
    val boardSetup = mockk<BoardActionHandler>()
    val pullRequest = mockk<PullRequestActionHandler>()
    val handler = GitHubActionHandler(
        issues = issues,
        board = board,
        gitHub = gitHub,
        repositorySetup = repositorySetup,
        boardSetup = boardSetup,
        pullRequest = pullRequest,
    )

    given(name = "перевод карточки") {
        justRun { board.move(makeItem(), status = IN_PROGRESS) }
        `when` {
            handler.perform(makeMoveToInProgress())
            then {
                verifySequence {
                    issues.nodeId(ISSUE)
                    board.item(issue = ISSUE, nodeId = NODE_ID)
                    board.move(makeItem(), status = IN_PROGRESS)
                }
            }
        }
    }

    given(name = "правка тела задачи") {
        justRun { issues.editBody(ISSUE, BODY_HANDLER_TEXT) }
        `when` {
            handler.perform(makeHandlerBodyEdit())
            then {
                verifySequence { issues.editBody(ISSUE, BODY_HANDLER_TEXT) }
            }
        }
    }

    given(name = "создание ветки") {
        every { gitHub.read(makeMainRefArgs()) } returns BRANCH_HANDLER_REF_TEXT
        every { gitHub.write(makeDevRefCreateArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerDevCreate())
            then {
                verifySequence {
                    gitHub.read(makeMainRefArgs())
                    gitHub.write(makeDevRefCreateArgs())
                }
            }
        }
    }

    given(name = "ветка по умолчанию") {
        every { gitHub.write(makeDevDefaultArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerDevDefault())
            then {
                verifySequence { gitHub.write(makeDevDefaultArgs()) }
            }
        }
    }

    given(name = "удаление ветки") {
        every { gitHub.write(makeMainDeleteArgs()) } returns ""
        `when` {
            handler.perform(makeHandlerMainDelete())
            then {
                verifySequence { gitHub.write(makeMainDeleteArgs()) }
            }
        }
    }

    given(name = "действие шага над репозиторием") {
        justRun { repositorySetup.perform(makeRepositorySettingsUpdate()) }
        `when` {
            handler.perform(makeRepositorySettingsUpdate())
            then {
                verifySequence { repositorySetup.perform(makeRepositorySettingsUpdate()) }
            }
        }
    }

    given(name = "действие шага «доска»") {
        justRun { boardSetup.perform(makeFreshBoardLink()) }
        `when` {
            handler.perform(makeFreshBoardLink())
            then {
                verifySequence { boardSetup.perform(makeFreshBoardLink()) }
            }
        }
    }

    given(name = "действие PR — итог обработчика PR") {
        every { pullRequest.perform(makeHandlerCreate()) } returns PR_HANDLER_URL
        `when` {
            val result = handler.perform(makeHandlerCreate())
            then {
                result shouldBe PR_HANDLER_URL
                verifySequence { pullRequest.perform(makeHandlerCreate()) }
            }
        }
    }

    given(name = "новая задача сразу в Backlog") {
        every {
            issues.create(
                title = CREATED_TITLE,
                body = CREATED_BODY,
                label = CREATED_LABEL,
                parent = null,
                blockedBy = emptyList(),
            )
        } returns CREATED_ISSUE
        every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
        every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
        every {
            board.add(
                issue = CREATED_ISSUE,
                databaseId = CREATED_DATABASE_ID,
                nodeId = CREATED_NODE_ID,
            )
        } returns makeCreatedBacklogItem()
        `when` {
            val result = handler.perform(makeHandlerTaskCreate())
            then {
                result shouldBe CREATED_RESULT
                verifySequence {
                    issues.create(
                        title = CREATED_TITLE,
                        body = CREATED_BODY,
                        label = CREATED_LABEL,
                        parent = null,
                        blockedBy = emptyList(),
                    )
                    issues.databaseId(CREATED_ISSUE)
                    issues.nodeId(CREATED_ISSUE)
                    board.add(
                        issue = CREATED_ISSUE,
                        databaseId = CREATED_DATABASE_ID,
                        nodeId = CREATED_NODE_ID,
                    )
                }
            }
        }
    }

    given(name = "подзадача с блокером: статус переводится в Backlog") {
        every {
            issues.create(
                title = CREATED_TITLE,
                body = CREATED_BODY,
                label = CREATED_LABEL,
                parent = CREATED_PARENT,
                blockedBy = listOf(element = CREATED_BLOCKER),
            )
        } returns CREATED_ISSUE
        every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
        every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
        every {
            board.add(
                issue = CREATED_ISSUE,
                databaseId = CREATED_DATABASE_ID,
                nodeId = CREATED_NODE_ID,
            )
        } returns makeCreatedGroomedItem()
        justRun { board.move(makeCreatedGroomedItem(), status = BACKLOG) }
        `when` {
            handler.perform(makeHandlerSubtaskCreate())
            then {
                verifySequence {
                    issues.create(
                        title = CREATED_TITLE,
                        body = CREATED_BODY,
                        label = CREATED_LABEL,
                        parent = CREATED_PARENT,
                        blockedBy = listOf(element = CREATED_BLOCKER),
                    )
                    issues.databaseId(CREATED_ISSUE)
                    issues.nodeId(CREATED_ISSUE)
                    board.add(
                        issue = CREATED_ISSUE,
                        databaseId = CREATED_DATABASE_ID,
                        nodeId = CREATED_NODE_ID,
                    )
                    board.move(makeCreatedGroomedItem(), status = BACKLOG)
                }
            }
        }
    }

    given(name = "задача создана, доски нет") {
        every {
            issues.create(
                title = CREATED_TITLE,
                body = CREATED_BODY,
                label = CREATED_LABEL,
                parent = null,
                blockedBy = emptyList(),
            )
        } returns CREATED_ISSUE
        every { issues.databaseId(CREATED_ISSUE) } returns CREATED_DATABASE_ID
        every { issues.nodeId(CREATED_ISSUE) } returns CREATED_NODE_ID
        every {
            board.add(
                issue = CREATED_ISSUE,
                databaseId = CREATED_DATABASE_ID,
                nodeId = CREATED_NODE_ID,
            )
        } throws TaskError.Refusal(message = NO_BOARD_REFUSAL)
        shouldThrowWithMessageTest<TaskError.Failure>(message = NOT_IN_BACKLOG_MESSAGE) {
            handler.perform(makeHandlerTaskCreate())
        }
    }

    withGivens(
        nameFn = { case -> "создание вехи: ${case.arg1}" },
        case(
            arg1 = "без срока",
            arg2 = makeHandlerStageCreate(),
            arg3 = makeStageCreateArgs(),
        ),
        case(
            arg1 = "со сроком",
            arg2 = makeHandlerStageCreateWithDue(),
            arg3 = makeStageCreateWithDueArgs(),
        ),
    ) { _, action, args ->
        every { gitHub.write(args) } returns STAGE_HANDLER_RESPONSE
        `when` {
            val result = handler.perform(action)
            then {
                result shouldBe STAGE_HANDLER_URL
                verifySequence { gitHub.write(args) }
            }
        }
    }
})
