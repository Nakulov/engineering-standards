package io.github.nakulov.standards.task.newtask

import io.github.nakulov.kotestkit.then
import io.github.nakulov.kotestkit.`when`
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifySequence

class NewRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource> {
        every { findFileText(NEW_TEMPLATE_PATH) } returns TASK_TEMPLATE_TEXT
        every { findFileText(NEW_BODY_PATH) } returns NEW_BODY
        every { getIssueTemplateTypes() } returns makeNewTypes()
    }

    given(name = "шаблон типа есть: шаблон и тело") {
        `when` {
            val facts = makeNewRequest().collectNewFacts(source)
            then {
                facts shouldBe makeCollectedNewFacts()
                verifySequence {
                    source.findFileText(NEW_TEMPLATE_PATH)
                    source.findFileText(NEW_BODY_PATH)
                }
            }
        }
    }

    given(name = "шаблона типа нет: список типов") {
        every { source.findFileText(NEW_TEMPLATE_PATH) } returns null
        `when` {
            val facts = makeNewRequest().collectNewFacts(source)
            then {
                facts shouldBe makeNoTemplateNewFacts()
                verifySequence {
                    source.findFileText(NEW_TEMPLATE_PATH)
                    source.getIssueTemplateTypes()
                }
            }
        }
    }
})
