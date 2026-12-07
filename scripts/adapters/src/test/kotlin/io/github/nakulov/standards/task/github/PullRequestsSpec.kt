package io.github.nakulov.standards.task.github

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class PullRequestsSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val pullRequests = PullRequests(gitHub)

    shouldReturnTest(expected = PULL_URL) {
        every { gitHub.write(makeCreateDraftArgs()) } returns CREATE_OUTPUT
        pullRequests.create(
            base = "dev",
            head = "task/13-x",
            title = "Заголовок",
            body = "Тело",
            draft = true,
        )
    }

    shouldReturnTest(expected = PULL_URL) {
        every { gitHub.write(makeCreateArgs()) } returns PULL_URL
        pullRequests.create(
            base = "dev",
            head = "long/13-x",
            title = "Заголовок",
            body = "Тело",
            draft = false,
        )
    }

    shouldReturnTest(expected = PULL_URL) {
        every { gitHub.write(makePrEditArgs()) } returns PULL_URL
        pullRequests.edit(head = "task/13-x", title = "Заголовок", body = "Тело")
    }

    withGivens(
        nameFn = { case -> "тело PR: ${case.arg2}" },
        case(arg1 = "Closes #13", arg2 = LINK_FIRST_JSON),
        case(arg1 = "Part of #13", arg2 = LINK_AFTER_COMMENT_JSON),
        case(arg1 = "Closes #13", arg2 = LINK_CRLF_JSON),
        case(arg1 = "", arg2 = LINK_LONE_CR_JSON),
        case(arg1 = "", arg2 = LINK_INLINE_JSON),
        case(arg1 = "", arg2 = LINK_NONE_JSON),
    ) { expected, json ->
        shouldReturnTest(expected) {
            every { gitHub.read(makeLinkArgs()) } returns json
            pullRequests.link(head = "task/13-x")
        }
    }

    given(name = "из черновика") {
        every { gitHub.write(makeReadyArgs()) } returns ""
        `when` {
            pullRequests.ready(head = "task/13-x")
            then {
                verifySequence { gitHub.write(makeReadyArgs()) }
            }
        }
    }
})
