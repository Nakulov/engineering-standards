package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class AdapterFactSourceSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val git = mockk<GitFacts> {
        every { getWorkspace() } returns makeCleanWorkspace()
        every { getBranch(BRANCH) } returns makeBranch(Sync.SAME)
    }
    val issues = mockk<Issues> {
        every { nodeId(ISSUE) } returns NODE_ID
    }
    val pullRequests = mockk<PullRequests>()
    val board = mockk<Board>()
    val source = AdapterFactSource(
        git = git,
        issues = issues,
        pullRequests = pullRequests,
        board = board,
    )

    shouldReturnTest(expected = makeCleanWorkspace()) {
        source.getWorkspace()
    }

    shouldReturnTest(expected = makeBranch(Sync.SAME), input = BRANCH) { name ->
        source.getBranch(name)
    }

    withGivens(
        nameFn = { case -> "задача: ${case.arg2}, статус на доске: ${case.arg3}" },
        case(arg1 = makeOpenTaskFacts(), arg2 = makeOpenTaskInfo(), arg3 = IN_PROGRESS),
        case(arg1 = makeClosedEpicFacts(), arg2 = makeClosedEpicInfo(), arg3 = DONE),
    ) { expected, info, status ->
        every { issues.info(ISSUE) } returns info
        every { board.item(issue = ISSUE, nodeId = NODE_ID) } returns makeBoardItem(status)
        shouldReturnTest(expected) {
            source.getTask(ISSUE)
        }
    }

    withGivens(
        nameFn = { case -> "статус на доске: «${case.arg2}»" },
        case(arg1 = NON_STANDARD_STATUS_MESSAGE, arg2 = NON_STANDARD_STATUS),
        case(arg1 = EMPTY_STATUS_MESSAGE, arg2 = ""),
    ) { message, status ->
        every { issues.info(ISSUE) } returns makeOpenTaskInfo()
        every { board.item(issue = ISSUE, nodeId = NODE_ID) } returns makeBoardItem(status)
        shouldThrowWithMessageTest<TaskError.Failure>(message) {
            source.getTask(ISSUE)
        }
    }

    given(name = "задачи нет на доске") {
        every { issues.info(ISSUE) } returns makeOpenTaskInfo()
        every { board.item(issue = ISSUE, nodeId = NODE_ID) } throws TaskError.Refusal(message = NOT_ON_BOARD_MESSAGE)
        shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
            source.getTask(ISSUE)
        }
    }

    given(name = "gh упал при чтении задачи") {
        every { issues.info(ISSUE) } throws TaskError.Failure(message = GH_FAILURE_MESSAGE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = GH_FAILURE_MESSAGE) {
            source.getTask(ISSUE)
        }
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "у ветки нет PR")) {
        every { issues.pullRequest(BRANCH) } returns null
        source.findPullRequest(BRANCH)
    }

    withGivens(
        nameFn = { case -> "связь в теле PR: «${case.arg2}», слит: ${case.arg3.merged}" },
        case(
            arg1 = makeMergedClosingPullRequestFacts(),
            arg2 = CLOSES_LINK,
            arg3 = makeMergedPullRequest(),
        ),
        case(
            arg1 = makeOpenClosingPullRequestFacts(),
            arg2 = CLOSES_LINK,
            arg3 = makeOpenPullRequest(),
        ),
        case(
            arg1 = makeMergedPartOfPullRequestFacts(),
            arg2 = PART_OF_LINK,
            arg3 = makeMergedPullRequest(),
        ),
        case(
            arg1 = makeOpenPartOfPullRequestFacts(),
            arg2 = PART_OF_LINK,
            arg3 = makeOpenPullRequest(),
        ),
    ) { expected, link, pullRequest ->
        every { issues.pullRequest(BRANCH) } returns pullRequest
        every { pullRequests.link(head = BRANCH) } returns link
        shouldReturnTest(expected) {
            source.findPullRequest(BRANCH)
        }
    }
})
