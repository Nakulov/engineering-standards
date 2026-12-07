package io.github.nakulov.standards.task.stage

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.fact.FactSource
import io.kotest.core.spec.IsolationMode
import io.kotest.core.spec.style.BehaviorSpec
import io.mockk.every
import io.mockk.mockk

class StageRequestSpec : BehaviorSpec({
    isolationMode = IsolationMode.InstancePerRoot

    val source = mockk<FactSource>()
    val request = makeStageRequest()

    // Нет шаблона — файл описания не читается: вызов без заглушки уронил бы тест.
    shouldReturnTest(expected = StageFacts(), options = TestOptions(name = "шаблона нет — описание не читается")) {
        every { source.findFileText(STAGE_TEMPLATE_PATH) } returns null
        request.collectStageFacts(source)
    }

    shouldReturnTest(expected = makeStageTemplateOnlyFacts(), options = TestOptions(name = "файла описания нет")) {
        every { source.findFileText(STAGE_TEMPLATE_PATH) } returns STAGE_TEMPLATE_TEXT
        every { source.findFileText(STAGE_BODY_PATH) } returns null
        request.collectStageFacts(source)
    }

    shouldReturnTest(expected = makeStageFilledFacts(), options = TestOptions(name = "шаблон и описание прочитаны")) {
        every { source.findFileText(STAGE_TEMPLATE_PATH) } returns STAGE_TEMPLATE_TEXT
        every { source.findFileText(STAGE_BODY_PATH) } returns STAGE_BODY_TEXT
        request.collectStageFacts(source)
    }
})
