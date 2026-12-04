package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class RepositorySettingsFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "настройки: ${case.arg1}" },
        case(
            arg1 = "по стандарту",
            arg2 = makeStandardSettingsFacts(),
            arg3 = makeSettingsOkResult(),
        ),
        case(
            arg1 = "тело squash и wiki",
            arg2 = makeSquashMessageWikiFacts(),
            arg3 = makeSquashMessageWikiResult(),
        ),
        case(
            arg1 = "только заголовок squash",
            arg2 = makeSquashTitleFacts(),
            arg3 = makeSquashTitleResult(),
        ),
        case(
            arg1 = "wiki не пришла",
            arg2 = makeNoWikiFieldFacts(),
            arg3 = makeNoWikiFieldResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideRepositorySettings()
        }
    }
})
