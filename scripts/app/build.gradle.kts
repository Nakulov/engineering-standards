plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.ksp)
    alias(libs.plugins.standards.kotlin)
}

// Dagger — только здесь: классы :core и :adapters без аннотаций, сюда они подключаются через @Provides.
dependencies {
    implementation(projects.core)
    implementation(projects.adapters)
    implementation(libs.dagger)
    ksp(libs.dagger.compiler)
}

// Порог — 0: модуль пуст; замер ставит подзадача, которая переносит команды (KT-TEST-7).
standards {
    coverageMinBound = 0
}
