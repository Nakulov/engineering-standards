plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    implementation(projects.core)
}

// Порог — 0: модуль пуст; замер ставит подзадача, которая заполняет модуль (KT-TEST-7).
standards {
    coverageMinBound = 0
}
