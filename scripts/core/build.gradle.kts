plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.standards.kotlin)
}

// Ядро — чистая логика без внешнего мира: цель покрытия — всё (KT-TEST-7), порог не снижается.
standards {
    coverageMinBound = 100
}
