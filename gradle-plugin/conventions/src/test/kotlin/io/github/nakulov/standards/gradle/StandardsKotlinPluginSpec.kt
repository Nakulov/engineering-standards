package io.github.nakulov.standards.gradle

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec
import org.gradle.testkit.runner.TaskOutcome

class StandardsKotlinPluginSpec : BehaviorSpec({
    shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture = "clean") }

    shouldReturnTest(makeKmpCleanOutcomes()) {
        findCheckOutcomes(fixture = "kmp-clean", paths = makeKmpCheckTaskPaths())
    }

    shouldReturnTest(makeTargetBaselines()) {
        findCreatedBaselines(fixture = "kmp-violation", task = "detektBaselineMainAndroid")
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
        case(
            arg1 = makeKmpViolationFindings(),
            arg2 = "kmp-violation",
            arg3 = ".kt:",
        ),
    ) { expected, fixture, mark ->
        shouldReturnTest(expected) { findFailedCheckLines(fixture, mark) }
    }
})
