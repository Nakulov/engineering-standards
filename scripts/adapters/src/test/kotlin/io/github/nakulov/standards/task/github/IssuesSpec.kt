package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class IssuesSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val issues = Issues(gitHub = gitHub)

    shouldReturnTest(makeOpenTaskInfo()) {
        every { gitHub.read(args = makeStateArgs()) } returns "OPEN\tprocess,type:task"
        every { gitHub.listRest(path = BLOCKERS_PATH, jq = BLOCKERS_JQ) } returns listOf("3", "8")
        issues.info(number = ISSUE)
    }

    shouldReturnTest(makeClosedUntypedInfo()) {
        every { gitHub.read(args = makeStateArgs()) } returns "CLOSED\t"
        every { gitHub.listRest(path = BLOCKERS_PATH, jq = BLOCKERS_JQ) } returns emptyList()
        issues.info(number = ISSUE)
    }

    shouldReturnTest(expected = CREATED_ISSUE) {
        every { gitHub.write(args = makeCreateIssueArgs()) } returns "https://github.com/owner/repo/issues/40"
        issues.create(
            title = "Задача",
            body = "Тело",
            label = "type:task",
            parent = PARENT,
            blockedBy = makeBlockedBy(),
        )
    }

    shouldReturnTest(expected = CREATED_PLAIN_ISSUE) {
        every { gitHub.write(args = makeCreatePlainIssueArgs()) } returns "https://github.com/owner/repo/issues/41"
        issues.create(
            title = "Задача",
            body = "Тело",
            label = "type:bug",
            parent = null,
            blockedBy = emptyList(),
        )
    }

    shouldReturnTest(expected = "9013") {
        every { gitHub.read(args = makeDatabaseIdArgs()) } returns "9013"
        issues.databaseId(number = ISSUE)
    }

    shouldReturnTest(expected = "I_kwDOissue13") {
        every { gitHub.read(args = makeNodeIdArgs()) } returns "I_kwDOissue13"
        issues.nodeId(number = ISSUE)
    }

    shouldReturnTest(expected = "Тело задачи") {
        every { gitHub.read(args = makeBodyArgs()) } returns "Тело задачи"
        issues.body(number = ISSUE)
    }

    shouldReturnTest(Unit) {
        every { gitHub.write(args = makeEditBodyArgs()) } returns "https://github.com/owner/repo/issues/13"
        issues.editBody(number = ISSUE, body = "Новое тело")
    }

    shouldReturnTest(PullRequest(number = 30, merged = true)) {
        every { gitHub.read(args = makePullRequestArgs()) } returns "30\tMERGED"
        issues.pullRequest(branch = BRANCH)
    }

    shouldReturnTest(PullRequest(number = 31, merged = false)) {
        every { gitHub.read(args = makePullRequestArgs()) } returns "31\tOPEN"
        issues.pullRequest(branch = BRANCH)
    }

    shouldReturnTest(expected = null) {
        every { gitHub.read(args = makePullRequestArgs()) } throws makeNoPullRequestFailure()
        issues.pullRequest(branch = BRANCH)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(message = BAD_GATEWAY_MESSAGE) {
        every { gitHub.read(args = makePullRequestArgs()) } throws makeBadGatewayFailure()
        issues.pullRequest(branch = BRANCH)
    }
})
