plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
    id(/* id = */ "standards.kotlin")
}

dependencies {
    implementation(project(/* path = */ ":core"))
}

// Порог — 0: модуль пуст; замер ставит подзадача, которая заполняет модуль (KT-TEST-7).
standards {
    coverageMinBound = 0
}
