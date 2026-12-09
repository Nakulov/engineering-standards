package io.github.nakulov.standards.task.fact

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.board.Board
import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.github.GitHub
import io.github.nakulov.standards.task.github.Issues
import io.github.nakulov.standards.task.github.PullRequests
import io.github.nakulov.standards.task.release.CheckState
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class GitHubFactsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val issues = mockk<Issues> {
        every { nodeId(ISSUE) } returns NODE_ID
    }
    val pullRequests = mockk<PullRequests>()
    val board = mockk<Board>()
    val gitHub = mockk<GitHub>()
    val facts = GitHubFacts(
        issues = issues,
        pullRequests = pullRequests,
        board = board,
        gitHub = gitHub,
    )

    withGivens(
        nameFn = { case -> "задача: ${case.arg2}, статус на доске: ${case.arg3}" },
        case(arg1 = makeOpenTaskFacts(), arg2 = makeOpenTaskInfo(), arg3 = IN_PROGRESS),
        case(arg1 = makeClosedEpicFacts(), arg2 = makeClosedEpicInfo(), arg3 = DONE),
        case(
            arg1 = makeOpenResearchFacts(),
            arg2 = makeOpenResearchInfo(),
            arg3 = GROOMED,
        ),
    ) { expected, info, status ->
        every { issues.info(ISSUE) } returns info
        every { board.item(issue = ISSUE, nodeId = NODE_ID) } returns makeBoardItem(status)
        shouldReturnTest(expected) {
            facts.getTask(ISSUE)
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
            facts.getTask(ISSUE)
        }
    }

    given(name = "задачи нет на доске") {
        every { issues.info(ISSUE) } returns makeOpenTaskInfo()
        every { board.item(issue = ISSUE, nodeId = NODE_ID) } throws TaskError.Refusal(message = NOT_ON_BOARD_MESSAGE)
        shouldThrowWithMessageTest<TaskError.Refusal>(message = NOT_ON_BOARD_MESSAGE) {
            facts.getTask(ISSUE)
        }
    }

    given(name = "gh упал при чтении задачи") {
        every { issues.info(ISSUE) } throws TaskError.Failure(message = GH_FAILURE_MESSAGE)
        shouldThrowWithMessageTest<TaskError.Failure>(message = GH_FAILURE_MESSAGE) {
            facts.getTask(ISSUE)
        }
    }

    shouldReturnTest(expected = GITHUB_FACTS_BODY, input = ISSUE) { number ->
        every { issues.body(number) } returns GITHUB_FACTS_BODY
        facts.getIssueBody(number)
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "у ветки нет PR")) {
        every { issues.pullRequest(BRANCH) } returns null
        facts.findPullRequest(BRANCH)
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
            facts.findPullRequest(BRANCH)
        }
    }

    withGivens(
        nameFn = { case -> "права токена: ${case.arg1.scopes}, администратор: ${case.arg3}" },
        case(arg1 = makeTokenEnvironment(), arg2 = USER_HEADERS, arg3 = ADMIN),
        case(arg1 = makeCompactEnvironment(), arg2 = COMPACT_HEADERS, arg3 = ADMIN),
        case(arg1 = makeNoScopesEnvironment(), arg2 = NO_SCOPES_HEADERS, arg3 = NOT_ADMIN),
        case(arg1 = makeNoScopesEnvironment(), arg2 = NO_SCOPES_HEADERS, arg3 = NO_PERMISSIONS),
    ) { expected, headers, admin ->
        every { gitHub.read(makeUserArgs()) } returns headers
        every { gitHub.read(makeAdminArgs()) } returns admin
        shouldReturnTest(expected) {
            facts.getEnvironment()
        }
    }

    withGivens(
        nameFn = { case -> "проверка check: ${case.arg1}" },
        case(arg1 = CheckState.SUCCESS, arg2 = CHECK_RUNS_SUCCESS),
        case(arg1 = CheckState.FAILED, arg2 = CHECK_RUNS_FAILURE),
        case(arg1 = CheckState.PENDING, arg2 = CHECK_RUNS_PENDING),
        case(arg1 = CheckState.MISSING, arg2 = CHECK_RUNS_EMPTY),
    ) { expected, json ->
        every { gitHub.read(makeCommitCheckRunsArgs()) } returns json
        shouldReturnTest(expected) {
            facts.getCheckState(CHECK_COMMIT)
        }
    }
})
