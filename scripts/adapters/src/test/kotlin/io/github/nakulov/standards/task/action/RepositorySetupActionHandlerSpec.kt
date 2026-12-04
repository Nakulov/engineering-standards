package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class RepositorySetupActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val handler = RepositorySetupActionHandler(gitHub)

    given(name = "настройки: строки, булево и squash-пара") {
        every { gitHub.write(makeRepositorySettingsPatchArgs()) } returns ""
        `when` {
            handler.perform(makeRepositorySettingsUpdate())
            then {
                verifySequence { gitHub.write(makeRepositorySettingsPatchArgs()) }
            }
        }
    }
})
