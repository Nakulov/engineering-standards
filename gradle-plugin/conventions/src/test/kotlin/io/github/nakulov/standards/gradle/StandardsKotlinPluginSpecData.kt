package io.github.nakulov.standards.gradle

import org.gradle.testkit.runner.TaskOutcome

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
        ":detektMainAndroid",
        ":koverVerify",
        ":detekt",
    )
}

fun makeKmpCleanOutcomes(): List<TaskOutcome?> {
    return listOf(
        TaskOutcome.SUCCESS,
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

fun makeTargetBaselines(): List<String> {
    return listOf("detekt-baseline-mainAndroid.xml")
}
