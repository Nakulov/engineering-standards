package io.github.nakulov.standards.gradle

import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec
import org.gradle.testkit.runner.TaskOutcome

private const val KMP_VIOLATION = "kmp-violation"

class StandardsKotlinPluginSpec : BehaviorSpec({
    shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(fixture = "clean") }

    shouldReturnTest(makeJvmCleanOutcomes()) {
        findCheckOutcomes(fixture = "clean", paths = makeJvmCheckTaskPaths())
    }

    shouldReturnTest(makeKmpCleanOutcomes()) {
        findCheckOutcomes(fixture = "kmp-clean", paths = makeKmpCheckTaskPaths())
    }

    shouldReturnTest(makeDesktopCleanOutcomes()) {
        findCheckOutcomes(fixture = "kmp-desktop", paths = makeDesktopCheckTaskPaths())
    }

    shouldReturnTest(makeTargetBaselines()) {
        findCreatedBaselines(fixture = KMP_VIOLATION, task = "detektBaselineMainAndroid")
    }

    shouldReturnTest(makeDesktopBaselines()) {
        findCreatedBaselines(fixture = "kmp-desktop", task = "detektBaselineMainDesktop")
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
            arg2 = KMP_VIOLATION,
            arg3 = ".kt:",
        ),
    ) { expected, fixture, mark ->
        shouldReturnTest(expected) { findFailedCheckLines(fixture, mark) }
    }
})
