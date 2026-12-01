plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures`
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    implementation(projects.core)
    implementation(libs.jakarta.inject)
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
    testImplementation(libs.mockk)
}

// Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
tasks.test {
    useJUnitPlatform()
}

// Порог — 0: модуль пуст; замер ставит подзадача, которая заполняет модуль (KT-TEST-7).
standards {
    coverageMinBound = 0
}
