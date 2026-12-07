package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.standards.task.github.StageBody
import io.kotest.core.spec.style.BehaviorSpec

class StageTemplateSpec : BehaviorSpec({
    // Шаблон пуст по построению: все разделы без текста. Правка шаблона этапа, которая добавляет, убирает или
    // переименовывает раздел, видна в диффе ожидания — и в проверке описания, которую делает task stage create.
    shouldReturnTest(
        expected = listOf(
            "Цель",
            "Критерий завершения",
            "Не входит",
            "Эпики и порядок",
        ),
        options = TestOptions(name = "разделы шаблона этапа репозитория"),
    ) {
        val template = readStageTemplate()
        StageBody.emptySections(template = template, text = "")
    }
})
