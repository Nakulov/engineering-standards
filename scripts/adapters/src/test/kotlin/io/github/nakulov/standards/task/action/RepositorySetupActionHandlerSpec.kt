package io.github.nakulov.standards.task.action

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.task.github.GitHub
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.verifySequence

class RepositorySetupActionHandlerSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val gitHub = mockk<GitHub>()
    val labels = mockk<LabelActionHandler>()
    val handler = RepositorySetupActionHandler(gitHub, labels)

    given(name = "настройки: строки, булево и squash-пара") {
        every { gitHub.write(makeRepositorySettingsPatchArgs()) } returns ""
        `when` {
            handler.perform(makeRepositorySettingsUpdate())
            then {
                verifySequence { gitHub.write(makeRepositorySettingsPatchArgs()) }
            }
        }
    }

    given(name = "создать ruleset: тело в stdin") {
        every { gitHub.write(makeRulesetCreateArgs(), input = TAGS_RULESET_BODY) } returns RULESET_WRITE_RESPONSE
        `when` {
            handler.perform(makeTagsRulesetCreate())
            then {
                verifySequence { gitHub.write(makeRulesetCreateArgs(), input = TAGS_RULESET_BODY) }
            }
        }
    }

    given(name = "перезаписать ruleset: параметры правил, обязательная проверка, выключен") {
        every { gitHub.write(makeDevRulesetUpdateArgs(), input = DEV_RULESET_BODY) } returns RULESET_WRITE_RESPONSE
        `when` {
            handler.perform(makeDevRulesetUpdate())
            then {
                verifySequence { gitHub.write(makeDevRulesetUpdateArgs(), input = DEV_RULESET_BODY) }
            }
        }
    }

    given(name = "снять классическую защиту dev") {
        every { gitHub.write(makeDevProtectionDeleteArgs()) } returns ""
        `when` {
            handler.perform(makeDevProtectionDelete())
            then {
                verifySequence { gitHub.write(makeDevProtectionDeleteArgs()) }
            }
        }
    }

    given(name = "действие над меткой — обработчику меток") {
        justRun { labels.perform(makeGoodFirstIssueDelete()) }
        `when` {
            handler.perform(makeGoodFirstIssueDelete())
            then {
                verifySequence { labels.perform(makeGoodFirstIssueDelete()) }
            }
        }
    }
})
