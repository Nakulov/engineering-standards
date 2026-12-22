package io.github.nakulov.standards.gradle

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec
import org.gradle.testkit.runner.TaskOutcome

private const val DETEKT_TEST_DESKTOP = "detektTestDesktop"
private const val KMP_VIOLATION = "kmp-violation"
private const val CLEAN = "clean"
private const val KMP_DESKTOP = "kmp-desktop"
private const val ANDROID_VIOLATION = "android-violation"
private const val KT_LINE_MARK = ".kt:"

class StandardsKotlinPluginSpec : BehaviorSpec({
    shouldReturnTest(TaskOutcome.SUCCESS) { findCheckOutcome(CLEAN) }

    withGivens(
        nameFn = { case -> "состав check: ${case.arg2}" },
        case(
            arg1 = makeJvmCleanOutcomes(),
            arg2 = CLEAN,
            arg3 = makeJvmCheckTaskPaths(),
        ),
        case(
            arg1 = makeKmpCleanOutcomes(),
            arg2 = "kmp-clean",
            arg3 = makeKmpCheckTaskPaths(),
        ),
        case(
            arg1 = makeDesktopCleanOutcomes(),
            arg2 = KMP_DESKTOP,
            arg3 = makeDesktopCheckTaskPaths(),
        ),
        case(
            arg1 = makeAndroidCleanOutcomes(),
            arg2 = "android-clean",
            arg3 = makeAndroidCheckTaskPaths(),
        ),
        case(
            arg1 = makeKmpAndroidLibraryOutcomes(),
            arg2 = "kmp-android-library",
            arg3 = makeKmpAndroidLibraryTaskPaths(),
        ),
    ) { expected, fixture, paths ->
        shouldReturnTest(expected) { findCheckOutcomes(fixture, paths) }
    }

    withGivens(
        nameFn = { case -> "бейзлайн: ${case.arg3}" },
        case(
            arg1 = makeTargetBaselines(),
            arg2 = KMP_VIOLATION,
            arg3 = "detektBaselineMainAndroid",
        ),
        case(
            arg1 = makeDesktopBaselines(),
            arg2 = KMP_DESKTOP,
            arg3 = "detektBaselineMainDesktop",
        ),
        case(
            arg1 = makeReleaseBaselines(),
            arg2 = ANDROID_VIOLATION,
            arg3 = "detektBaselineRelease",
        ),
    ) { expected, fixture, task ->
        shouldReturnTest(expected) { findCreatedBaselines(fixture, task) }
    }

    shouldReturnTest(
        TaskOutcome.SUCCESS,
        options = TestOptions(name = "образец с тестами KMP без находок: $DETEKT_TEST_DESKTOP"),
    ) {
        findCopyTaskOutcome(fixture = "kmp-tests-clean", DETEKT_TEST_DESKTOP)
    }

    withGivens(
        nameFn = { case -> "образец с тестами KMP: ${case.arg2}" },
        case(arg1 = makeKmpTestFindings(), arg2 = DETEKT_TEST_DESKTOP),
        case(arg1 = makeTestPackageFindings(), arg2 = "detektMainDesktop"),
    ) { expected, task ->
        shouldReturnTest(expected) { findCopyFindings(fixture = "kmp-tests-violation", task) }
    }

    withGivens(
        nameFn = { case -> "образец: ${case.arg2}" },
        case(arg1 = makeViolationFindings(), arg2 = "violation", arg3 = KT_LINE_MARK),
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
            arg3 = KT_LINE_MARK,
        ),
        case(
            arg1 = makeAndroidViolationFindings(),
            arg2 = ANDROID_VIOLATION,
            arg3 = KT_LINE_MARK,
        ),
        case(
            arg1 = makeNoKotlinOutput(),
            arg2 = "android-no-kotlin",
            arg3 = "standards.kotlin требует",
        ),
        case(
            arg1 = makeNoKotlinOutput(),
            arg2 = "android-dynamic-feature",
            arg3 = "standards.kotlin требует",
        ),
    ) { expected, fixture, mark ->
        shouldReturnTest(expected) { findFailedCheckLines(fixture, mark) }
    }
})
