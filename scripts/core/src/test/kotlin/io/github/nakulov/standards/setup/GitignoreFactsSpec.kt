package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class GitignoreFactsSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> ".gitignore: ${case.arg1}" },
        case(arg1 = "файла нет", arg2 = makeGitignoreFacts(current = null), arg3 = makeMissingBlockResult()),
        case(
            arg1 = "блок отличается",
            arg2 = makeGitignoreFacts(GITIGNORE_OLD),
            arg3 = makeDifferentBlockResult(),
        ),
        case(
            arg1 = "блок не первый",
            arg2 = makeGitignoreFacts(GITIGNORE_NOT_FIRST),
            arg3 = makeNotFirstBlockResult(),
        ),
        case(
            arg1 = "блок совпадает и первый",
            arg2 = makeGitignoreFacts(GITIGNORE_WITH_PROJECT),
            arg3 = makeEmptyGitignoreResult(),
        ),
        case(
            arg1 = "только начало блока",
            arg2 = makeGitignoreFacts(GITIGNORE_START_ONLY),
            arg3 = makeUnpairedResult(),
        ),
        case(
            arg1 = "метки наоборот",
            arg2 = makeGitignoreFacts(GITIGNORE_REVERSED),
            arg3 = makeUnpairedResult(),
        ),
    ) { name, facts, expected ->
        shouldReturnTest(expected, options = TestOptions(name)) {
            facts.decideGitignoreBlock()
        }
    }
})
