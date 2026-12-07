package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.kotestkit.withGivens
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class IssuesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val issues = Issues(gitHub)

    withGivens(
        nameFn = { case -> "задача: ${case.arg2}" },
        case(arg1 = makeOpenTaskInfo(), arg2 = OPEN_STATE_JSON, arg3 = BLOCKERS_JSON),
        case(arg1 = makeClosedUntypedInfo(), arg2 = CLOSED_STATE_JSON, arg3 = NO_BLOCKERS_JSON),
    ) { expected, state, blockers ->
        shouldReturnTest(expected) {
            every { gitHub.read(makeStateArgs()) } returns state
            every { gitHub.readPages(BLOCKERS_PATH) } returns blockers
            issues.info(number = ISSUE)
        }
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = BROKEN_STATE_MESSAGE) {
        every { gitHub.read(makeStateArgs()) } returns BROKEN_STATE_JSON
        issues.info(number = ISSUE)
    }

    shouldReturnTest(expected = CREATED_ISSUE) {
        every { gitHub.write(makeCreateIssueArgs()) } returns "https://github.com/owner/repo/issues/40"
        issues.create(
            title = "Задача",
            body = "Тело",
            label = "type:task",
            parent = PARENT,
            blockedBy = makeBlockedBy(),
        )
    }

    shouldReturnTest(expected = CREATED_PLAIN_ISSUE) {
        every { gitHub.write(makeCreatePlainIssueArgs()) } returns "https://github.com/owner/repo/issues/41"
        issues.create(
            title = "Задача",
            body = "Тело",
            label = "type:bug",
            parent = null,
            blockedBy = emptyList(),
        )
    }

    shouldReturnTest(expected = "9013") {
        every { gitHub.read(makeDatabaseIdArgs()) } returns ISSUE_ID_JSON
        issues.databaseId(number = ISSUE)
    }

    shouldReturnTest(expected = "I_kwDOissue13") {
        every { gitHub.read(makeNodeIdArgs()) } returns NODE_ID_JSON
        issues.nodeId(number = ISSUE)
    }

    shouldReturnTest(expected = TAB_NEWLINE_BODY) {
        every { gitHub.read(makeBodyArgs()) } returns BODY_JSON
        issues.body(number = ISSUE)
    }

    shouldReturnTest(Unit) {
        every { gitHub.write(makeEditBodyArgs()) } returns "https://github.com/owner/repo/issues/13"
        issues.editBody(number = ISSUE, body = "Новое тело")
    }

    withGivens(
        nameFn = { case -> "PR: ${case.arg2}" },
        case(arg1 = PullRequest(number = 30, merged = true), arg2 = MERGED_PR_JSON),
        case(arg1 = PullRequest(number = 31, merged = false), arg2 = OPEN_PR_JSON),
    ) { expected, json ->
        shouldReturnTest(expected) {
            every { gitHub.read(makePullRequestArgs()) } returns json
            issues.pullRequest(BRANCH)
        }
    }

    shouldReturnTest(expected = null) {
        every { gitHub.read(makePullRequestArgs()) } throws makeNoPullRequestFailure()
        issues.pullRequest(BRANCH)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = BAD_GATEWAY_MESSAGE) {
        every { gitHub.read(makePullRequestArgs()) } throws makeBadGatewayFailure()
        issues.pullRequest(BRANCH)
    }
})
