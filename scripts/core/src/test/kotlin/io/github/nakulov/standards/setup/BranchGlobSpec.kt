package io.github.nakulov.standards.setup

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class BranchGlobSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "шаблон ${case.arg1}, ветка ${case.arg2}" },
        case(
            arg1 = "long/**",
            arg2 = "long/1-x",
            arg3 = true,
        ),
        case(
            arg1 = "long/**",
            arg2 = "longer/1-x",
            arg3 = false,
        ),
        case(
            arg1 = "long/*",
            arg2 = "long/1-x",
            arg3 = true,
        ),
        case(
            arg1 = "long/*",
            arg2 = "long/1-x/pr1",
            arg3 = false,
        ),
        case(
            arg1 = "**",
            arg2 = "long/1-x",
            arg3 = true,
        ),
        case(
            arg1 = "*",
            arg2 = "long/1-x",
            arg3 = false,
        ),
        case(
            arg1 = "dev",
            arg2 = "long/1-x",
            arg3 = false,
        ),
        case(
            arg1 = "long/1-*",
            arg2 = "long/1-x",
            arg3 = true,
        ),
        case(
            arg1 = "long.x",
            arg2 = "longax",
            arg3 = false,
        ),
        case(
            arg1 = "",
            arg2 = "dev",
            arg3 = false,
        ),
        case(
            arg1 = "long/**/x",
            arg2 = "long/a/b/x",
            arg3 = true,
        ),
        case(
            arg1 = "long/**/x",
            arg2 = "long/x",
            arg3 = false,
        ),
        case(
            arg1 = "long/**",
            arg2 = "long",
            arg3 = false,
        ),
        case(
            arg1 = "long/**",
            arg2 = "long/",
            arg3 = true,
        ),
        case(
            arg1 = "long/*",
            arg2 = "long/",
            arg3 = true,
        ),
        case(
            arg1 = "long/*",
            arg2 = "Long/1-x",
            arg3 = false,
        ),
    ) { pattern, branch, expected ->
        shouldReturnTest(expected) {
            BranchGlob(pattern).isMatching(branch)
        }
    }

    withGivens(
        nameFn = { case -> "поддержан: ${case.arg1}" },
        case(arg1 = "long/**", arg2 = true),
        case(arg1 = "!long/**", arg2 = false),
        case(arg1 = "long/?", arg2 = false),
        case(arg1 = "long/+", arg2 = false),
        case(arg1 = "long/[ab]", arg2 = false),
    ) { pattern, expected ->
        shouldReturnTest(expected) {
            BranchGlob(pattern).isSupported
        }
    }
})
