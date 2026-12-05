package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class PullRequestTemplateSpec : BehaviorSpec({
    // Тело целиком: правка шаблона PR, которая ломает связь, проверки или оставляет подсказки, видна в диффе ожидания.
    shouldReturnTest(
        expected = "Closes #13\n\n## Что меняет PR\n\n## Изменения\n\n## На что обратить внимание\n\n" +
            "## Отклонения от задачи\n\n## Как проверить\n1. \n\n## Проверки\n**Автоматически:**\n" +
            "- `./gradlew test` — прошла\n**Вручную:**\n- [ ]\n",
        options = TestOptions(name = "тело PR из шаблона репозитория"),
    ) {
        composeRepoTemplateBody()
    }
})
