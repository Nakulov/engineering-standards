plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.standards.kotlin)
}

dependencies {
    testImplementation(libs.jimfs)
    testImplementation(libs.kotestkit)
}

// Kotest — на JUnit Platform: плагин standards.kotlin его не включает, без строки Gradle не найдёт спеки.
tasks.test {
    useJUnitPlatform()
}

// Ядро — чистая логика без внешнего мира: цель покрытия — всё (KT-TEST-7), порог не снижается.
standards {
    coverageMinBound = 100
}
