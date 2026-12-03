package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class InitialBranchFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "ветки: ${case.arg1}" },
        case(
            arg1 = "пусто, локально есть коммиты",
            arg2 = makeLocalCommitsBranchFacts(),
            arg3 = makeLocalCommitsResult(),
        ),
        case(arg1 = "пустой репозиторий", arg2 = makeEmptyRepositoryBranchFacts(), arg3 = makeFirstCommitResult()),
        case(arg1 = "основная dev", arg2 = makeDevDefaultBranchFacts(), arg3 = makeDevDefaultResult()),
        case(arg1 = "main с историей", arg2 = makeMainHistoryBranchFacts(), arg3 = makeMainHistoryResult()),
        case(arg1 = "main, dev уже есть", arg2 = makeMainWithDevBranchFacts(), arg3 = makeMainWithDevResult()),
        case(arg1 = "main с одним коммитом", arg2 = makeBareMainBranchFacts(), arg3 = makeReplaceMainResult()),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideInitialBranch()
        }
    }
})
