package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class IssuesSpec :
    BehaviorSpec({
        isolationMode = IsolationMode.InstancePerRoot

        val gitHub = mockk<GitHub>()
        val issues = Issues(gitHub = gitHub)

        shouldReturnTest(makeOpenTaskInfo()) {
            every { gitHub.read(args = makeStateArgs()) } returns "OPEN\tprocess,type:task"
            every { gitHub.listRest(path = makeBlockersPath(), jq = makeBlockersJq()) } returns listOf("3", "8")
            issues.info(number = 13)
        }

        shouldReturnTest(makeClosedUntypedInfo()) {
            every { gitHub.read(args = makeStateArgs()) } returns "CLOSED\t"
            every { gitHub.listRest(path = makeBlockersPath(), jq = makeBlockersJq()) } returns emptyList()
            issues.info(number = 13)
        }

        shouldReturnTest(40) {
            every { gitHub.write(args = makeCreateIssueArgs()) } returns "https://github.com/owner/repo/issues/40"
            issues.create(title = "Задача", body = "Тело", label = "type:task", parent = 14, blockedBy = listOf(13, 8))
        }

        shouldReturnTest(41) {
            every { gitHub.write(args = makeCreatePlainIssueArgs()) } returns "https://github.com/owner/repo/issues/41"
            issues.create(title = "Задача", body = "Тело", label = "type:bug", parent = null, blockedBy = emptyList())
        }

        shouldReturnTest("9013") {
            every { gitHub.read(args = listOf("api", "repos/{owner}/{repo}/issues/13", "--jq", ".id")) } returns "9013"
            issues.databaseId(number = 13)
        }

        shouldReturnTest("I_kwDOissue13") {
            every { gitHub.read(args = makeNodeIdArgs()) } returns "I_kwDOissue13"
            issues.nodeId(number = 13)
        }

        shouldReturnTest("Тело задачи") {
            every { gitHub.read(args = makeBodyArgs()) } returns "Тело задачи"
            issues.body(number = 13)
        }

        shouldReturnTest(Unit) {
            every { gitHub.write(args = makeEditBodyArgs()) } returns "https://github.com/owner/repo/issues/13"
            issues.editBody(number = 13, body = "Новое тело")
        }

        shouldReturnTest(PullRequest(number = 30, merged = true)) {
            every { gitHub.read(args = makePullRequestArgs()) } returns "30\tMERGED"
            issues.pullRequest(branch = "task/13-x")
        }

        shouldReturnTest(PullRequest(number = 31, merged = false)) {
            every { gitHub.read(args = makePullRequestArgs()) } returns "31\tOPEN"
            issues.pullRequest(branch = "task/13-x")
        }

        shouldReturnTest(null) {
            every { gitHub.read(args = makePullRequestArgs()) } throws makeNoPullRequestFailure()
            issues.pullRequest(branch = "task/13-x")
        }

        shouldThrowWithMessageTest<TaskError.Failure>(PULL_REQUEST_BAD_GATEWAY_MESSAGE) {
            every { gitHub.read(args = makePullRequestArgs()) } throws makeBadGatewayFailure()
            issues.pullRequest(branch = "task/13-x")
        }
    })
