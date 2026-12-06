package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.github.PullRequests
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class PullRequestActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val pullRequests = mockk<PullRequests>()
    val handler = PullRequestActionHandler(pullRequests)

    given(name = "открыть черновик PR: итог — ссылка из gh") {
        every {
            pullRequests.create(
                base = PR_HANDLER_BASE,
                head = PR_HANDLER_HEAD,
                title = PR_HANDLER_TITLE,
                body = PR_HANDLER_BODY,
                draft = true,
            )
        } returns PR_HANDLER_URL
        `when` {
            val result = handler.perform(makeHandlerCreate())
            then {
                result shouldBe PR_HANDLER_URL
                verifySequence {
                    pullRequests.create(
                        base = PR_HANDLER_BASE,
                        head = PR_HANDLER_HEAD,
                        title = PR_HANDLER_TITLE,
                        body = PR_HANDLER_BODY,
                        draft = true,
                    )
                }
            }
        }
    }

    given(name = "открыть PR сразу к ревью: итог — ссылка из gh") {
        every {
            pullRequests.create(
                base = PR_HANDLER_BASE,
                head = PR_HANDLER_HEAD,
                title = PR_HANDLER_TITLE,
                body = PR_HANDLER_BODY,
                draft = false,
            )
        } returns PR_HANDLER_URL
        `when` {
            val result = handler.perform(makeHandlerCreateReady())
            then {
                result shouldBe PR_HANDLER_URL
                verifySequence {
                    pullRequests.create(
                        base = PR_HANDLER_BASE,
                        head = PR_HANDLER_HEAD,
                        title = PR_HANDLER_TITLE,
                        body = PR_HANDLER_BODY,
                        draft = false,
                    )
                }
            }
        }
    }

    given(name = "обновить PR: итог — ссылка из gh") {
        every {
            pullRequests.edit(
                PR_HANDLER_HEAD,
                PR_HANDLER_TITLE,
                PR_HANDLER_BODY,
            )
        } returns PR_HANDLER_URL
        `when` {
            val result = handler.perform(makeHandlerUpdate())
            then {
                result shouldBe PR_HANDLER_URL
                verifySequence {
                    pullRequests.edit(
                        PR_HANDLER_HEAD,
                        PR_HANDLER_TITLE,
                        PR_HANDLER_BODY,
                    )
                }
            }
        }
    }

    given(name = "перевод в ревью: итога нет") {
        justRun { pullRequests.ready(PR_HANDLER_HEAD) }
        `when` {
            val result = handler.perform(makeHandlerReady())
            then {
                result shouldBe null
                verifySequence { pullRequests.ready(PR_HANDLER_HEAD) }
            }
        }
    }
})
