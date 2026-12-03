package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class PluginSettingsFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "подключение: ${case.arg1}" },
        case(arg1 = "всё по стандарту", arg2 = makeConnectedPluginFacts(), arg3 = makeConnectedPluginResult()),
        case(arg1 = "пустые настройки", arg2 = makeEmptyPluginFacts(), arg3 = makeEmptySettingsResult()),
        case(
            arg1 = "чужой источник маркетплейса",
            arg2 = makeForeignMarketplaceFacts(),
            arg3 = makeForeignMarketplaceResult(),
        ),
        case(arg1 = "плагин выключен проектом", arg2 = makeDisabledPluginFacts(), arg3 = makeDisabledPluginResult()),
        case(arg1 = "нет одного разрешения", arg2 = makeTaskRuleOnlyFacts(), arg3 = makeJournalRuleResult()),
        case(
            arg1 = "репозиторий стандарта без разрешений",
            arg2 = makeBareStandardRepositoryFacts(),
            arg3 = makeBareStandardRepositoryResult(),
        ),
        case(
            arg1 = "репозиторий стандарта с разрешениями",
            arg2 = makeAllowedStandardRepositoryFacts(),
            arg3 = makeAllowedStandardRepositoryResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decidePluginSettings()
        }
    }
})
