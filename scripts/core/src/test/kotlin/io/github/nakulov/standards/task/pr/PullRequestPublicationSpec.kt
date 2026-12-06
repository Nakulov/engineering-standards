package io.github.nakulov.standards.task.pr

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class PullRequestPublicationSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "публикация: ${case.arg1}" },
        case(
            arg1 = "новый черновик без планов: проверка, отправка, PR",
            arg2 = makeNewDraftPublication(),
            arg3 = makeNewDraftPublicationDecision(),
        ),
        case(
            arg1 = "новый PR к ревью с планом: план убран первым, isDraft = false",
            arg2 = makeNewReadyPublication(),
            arg3 = makeNewReadyPublicationDecision(),
        ),
        case(
            arg1 = "открытый PR: обновление",
            arg2 = makeOpenPublication(),
            arg3 = makeOpenPublicationDecision(),
        ),
        case(
            arg1 = "текст без строки «Автоматически»: отказ шаблона",
            arg2 = makeNoAutomaticPublication(),
            arg3 = makeNoAutomaticPublicationDecision(),
        ),
    ) { name, publication, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            publication.decidePublication()
        }
    }
})
