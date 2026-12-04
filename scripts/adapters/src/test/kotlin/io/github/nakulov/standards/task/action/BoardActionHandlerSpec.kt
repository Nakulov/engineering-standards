package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class BoardActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val handler = BoardActionHandler(gitHub)

    given(name = "копия шаблона: без черновиков, название — имя репозитория") {
        every { gitHub.write(makeBoardCopyArgs()) } returns BOARD_WRITE_RESPONSE
        `when` {
            handler.perform(makeMyServiceBoardCopy())
            then {
                verifySequence { gitHub.write(makeBoardCopyArgs()) }
            }
        }
    }

    given(name = "связь доски с репозиторием") {
        every { gitHub.write(makeBoardLinkArgs()) } returns BOARD_WRITE_RESPONSE
        `when` {
            handler.perform(makeFreshBoardLink())
            then {
                verifySequence { gitHub.write(makeBoardLinkArgs()) }
            }
        }
    }

    given(name = "статусы: тело в stdin, у нового варианта нет id, описание с кавычкой и переводом строки") {
        every { gitHub.write(makeStatusOptionsArgs(), input = BOARD_STATUSES_BODY) } returns BOARD_WRITE_RESPONSE
        `when` {
            handler.perform(makeQuotedStatusesUpdate())
            then {
                verifySequence { gitHub.write(makeStatusOptionsArgs(), input = BOARD_STATUSES_BODY) }
            }
        }
    }
})
