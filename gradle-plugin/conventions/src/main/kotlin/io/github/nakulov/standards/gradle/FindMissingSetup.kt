package io.github.nakulov.standards.gradle

private const val PLUGIN_ID = "standards.kotlin"
private const val NO_KOTLIN = "$PLUGIN_ID требует Kotlin: примените в plugins " +
    "kotlin(\"jvm\"), kotlin(\"multiplatform\") или com.android.application / com.android.library " +
    "на AGP 9 без android.builtInKotlin=false."

// Только на целях JVM и Android detekt анализирует с типами и Kover считает покрытие: без них check молча пуст.
private const val NO_JVM_TARGET = "$PLUGIN_ID: нет цели JVM или Android — добавьте jvm() или android { } в kotlin { }."
private const val NO_BOUND = "$PLUGIN_ID: задайте порог покрытия — " +
    "standards { coverageMinBound = <замер, %> } (KT-TEST-7)."

internal fun findMissingSetup(
    hasKotlin: Boolean,
    hasJvmTarget: Boolean,
    coverageMinBound: Int?,
): String? {
    if (!hasKotlin) return NO_KOTLIN
    if (!hasJvmTarget) return NO_JVM_TARGET
    if (coverageMinBound == null) return NO_BOUND
    return null
}
