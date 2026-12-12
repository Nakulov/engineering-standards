package io.github.nakulov.standards.gradle

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec
import org.gradle.testkit.runner.TaskOutcome

class StandardsKotlinPluginSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "образец: ${case.arg1}" },
        case(arg1 = "clean"),
        case(arg1 = "kmp-clean"),
    ) { fixture ->
        shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture) }
    }

    withGivens(
        nameFn = { case -> "образец: ${case.arg2}" },
        case(arg1 = makeViolationFindings(), arg2 = "violation", arg3 = ".kt:"),
        case(arg1 = makeNoBoundOutput(), arg2 = "no-bound", arg3 = "standards.kotlin:"),
        case(arg1 = makeLowCoverageOutput(), arg2 = "low-coverage", arg3 = "Rule violated"),
        case(
            arg1 = makeNoJvmTargetOutput(),
            arg2 = "kmp-no-jvm-target",
            arg3 = "standards.kotlin:",
        ),
    ) { expected, fixture, mark ->
        shouldReturnTest(expected) { findFailedCheckLines(fixture, mark) }
    }
})
