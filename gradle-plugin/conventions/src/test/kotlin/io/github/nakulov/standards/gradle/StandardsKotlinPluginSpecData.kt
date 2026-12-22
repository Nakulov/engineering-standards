package io.github.nakulov.standards.gradle

import org.gradle.testkit.runner.TaskOutcome

private const val CLOCK_FINDING = "e: /src/commonMain/kotlin/sample/test/Clock.kt"

fun makeLowCoverageOutput(): List<String> {
    return listOf(
        "> Rule violated: lines covered percentage is 0.000000, but expected minimum is 100",
    )
}

fun makeNoBoundOutput(): List<String> {
    return listOf(
        "> standards.kotlin: задайте порог покрытия — standards { coverageMinBound = <замер, %> } (KT-TEST-7).",
    )
}

fun makeViolationFindings(): List<String> {
    return listOf(
        "e: /src/main/kotlin/sample/Names.kt:4:22 KT-FUN-6. Лямбда с неявным it: назовите параметр (`{ item -> … }`). [NoImplicitIt]",
    )
}

fun makeNoJvmTargetOutput(): List<String> {
    return listOf(
        "> standards.kotlin: нет цели JVM или Android — добавьте jvm() или android { } в kotlin { }.",
    )
}

fun makeKmpCheckTaskPaths(): List<String> {
    return listOf(
        ":detektMainDesktop",
        ":detektTestDesktop",
        ":detektMainAndroid",
        ":koverVerify",
        ":detekt",
    )
}

fun makeKmpCleanOutcomes(): List<TaskOutcome?> {
    return listOf(
        TaskOutcome.SUCCESS,
        TaskOutcome.NO_SOURCE,
        TaskOutcome.SUCCESS,
        TaskOutcome.SUCCESS,
        null,
    )
}

fun makeKmpViolationFindings(): List<String> {
    return listOf(
        "e: /src/androidMain/kotlin/sample/Names.kt:4:22 KT-FUN-6. Лямбда с неявным it: назовите параметр (`{ item -> … }`). [NoImplicitIt]",
    )
}

fun makeKmpTestFindings(): List<String> {
    return listOf(
        "e: /src/desktopTest/kotlin/sample/NamesSpec.kt:5:5 KT-KIT-13. Заглушка верхнего уровня спеки — " +
            "в блоке при создании мока `mockk<T> { … }`. [StubsInMockBlock]",
    )
}

fun makeTestPackageFindings(): List<String> {
    return listOf(
        "$CLOCK_FINDING:3:13 Newline expected after opening parenthesis [ClassSignature]",
        "$CLOCK_FINDING:3:29 Newline expected before closing parenthesis [ClassSignature]",
    )
}

fun makeTargetBaselines(): List<String> {
    return listOf("detekt-baseline-mainAndroid.xml")
}

fun makeDesktopBaselines(): List<String> {
    return listOf("detekt-baseline-mainDesktop.xml")
}

fun makeJvmCheckTaskPaths(): List<String> {
    return listOf(
        ":detektMain",
        ":detektTest",
        ":koverVerify",
        ":detekt",
    )
}

fun makeJvmCleanOutcomes(): List<TaskOutcome?> {
    return listOf(
        TaskOutcome.SUCCESS,
        TaskOutcome.NO_SOURCE,
        TaskOutcome.SUCCESS,
        null,
    )
}

fun makeDesktopCheckTaskPaths(): List<String> {
    return listOf(
        ":detektMainDesktop",
        ":koverVerify",
        ":detekt",
    )
}

fun makeDesktopCleanOutcomes(): List<TaskOutcome?> {
    return listOf(
        TaskOutcome.SUCCESS,
        TaskOutcome.SUCCESS,
        null,
    )
}
