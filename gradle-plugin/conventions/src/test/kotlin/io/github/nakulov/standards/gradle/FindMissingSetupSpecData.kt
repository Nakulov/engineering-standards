package io.github.nakulov.standards.gradle

const val COVERAGE_MIN_BOUND = 80
const val NO_KOTLIN_ERROR = "standards.kotlin требует Kotlin: примените в plugins " +
    "kotlin(\"jvm\"), kotlin(\"multiplatform\") или com.android.application / com.android.library " +
    "на AGP 9 без android.builtInKotlin=false."
const val NO_JVM_TARGET_ERROR = "standards.kotlin: нет цели JVM или Android — " +
    "добавьте jvm() или android { } в kotlin { }."
const val NO_BOUND_ERROR = "standards.kotlin: задайте порог покрытия — " +
    "standards { coverageMinBound = <замер, %> } (KT-TEST-7)."
