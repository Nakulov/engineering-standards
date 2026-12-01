plugins {
    alias(libs.plugins.kotlin.jvm)
    id(/* id = */ "standards.kotlin")
}

// Ядро — чистая логика без внешнего мира: цель покрытия — всё (KT-TEST-7), порог не снижается.
standards {
    coverageMinBound = 100
}
