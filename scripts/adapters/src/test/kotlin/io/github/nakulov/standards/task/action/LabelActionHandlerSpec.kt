package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class LabelActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val handler = LabelActionHandler(gitHub)

    given(name = "создать метку: имя, цвет, описание") {
        every { gitHub.write(makeLabelCreateArgs()) } returns LABEL_WRITE_RESPONSE
        `when` {
            handler.perform(makeTaskLabelCreate())
            then {
                verifySequence { gitHub.write(makeLabelCreateArgs()) }
            }
        }
    }

    given(name = "обновить метку: «:» в имени кодируется в пути") {
        every { gitHub.write(makeLabelUpdateArgs()) } returns LABEL_WRITE_RESPONSE
        `when` {
            handler.perform(makeTaskLabelUpdate())
            then {
                verifySequence { gitHub.write(makeLabelUpdateArgs()) }
            }
        }
    }

    given(name = "удалить метку: пробел в имени — %20") {
        every { gitHub.write(makeLabelDeleteArgs()) } returns ""
        `when` {
            handler.perform(makeGoodFirstIssueDelete())
            then {
                verifySequence { gitHub.write(makeLabelDeleteArgs()) }
            }
        }
    }
})
