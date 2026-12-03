package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class TaskLinkFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "ссылка: ${case.arg1}" },
        case(
            arg1 = "task не установлен",
            arg2 = makeNotInstalledLinkFacts(isBinInPath = true),
            arg3 = makeNotInstalledLinkResult(),
        ),
        case(
            arg1 = "task не установлен, папки ссылки нет в PATH",
            arg2 = makeNotInstalledLinkFacts(isBinInPath = false),
            arg3 = makeNotInstalledNoBinResult(),
        ),
        case(
            arg1 = "ссылки нет",
            arg2 = makeInstalledLinkFacts(LinkState.MISSING),
            arg3 = makeNewLinkResult(),
        ),
        case(
            arg1 = "обёртка прошлой версии",
            arg2 = makeInstalledLinkFacts(LinkState.OLD_WRAPPER),
            arg3 = makeWrapperLinkResult(),
        ),
        case(
            arg1 = "ссылка на установленный task",
            arg2 = makeInstalledLinkFacts(LinkState.TO_PROGRAM),
            arg3 = makeEmptyLinkResult(),
        ),
        case(
            arg1 = "чужая программа",
            arg2 = makeInstalledLinkFacts(LinkState.FOREIGN),
            arg3 = makeForeignLinkResult(),
        ),
        case(arg1 = "папки ссылки нет в PATH", arg2 = makeNoBinLinkFacts(), arg3 = makeNoBinLinkResult()),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideTaskLink()
        }
    }
})
